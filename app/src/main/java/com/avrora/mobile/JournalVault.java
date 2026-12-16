package com.avrora.mobile;

import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;
import org.json.JSONArray;
import org.json.JSONObject;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.GeneralSecurityException;
import java.util.*;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;

/** One authenticated snapshot, including URL keys and titles. Separate key from sessions. */
final class JournalVault {
    private static final String STORAGE="journal_v1", PREFIX="avrora-gcm-v1:", ALIAS="avrora.journal.v1";
    private final SharedPreferences prefs;
    private SecretKey key;
    private JSONObject data;
    private boolean failed,dirty;

    JournalVault(SharedPreferences prefs){this.prefs=prefs;}

    private SecretKey key(boolean create) throws Exception {
        if(key!=null)return key;
        KeyStore store=KeyStore.getInstance("AndroidKeyStore");store.load(null);
        java.security.Key existing=store.getKey(ALIAS,null);
        if(existing instanceof SecretKey)return key=(SecretKey)existing;
        if(!create||existing!=null)throw new GeneralSecurityException("Journal key unavailable");
        KeyGenerator g=KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore");
        g.init(new KeyGenParameterSpec.Builder(ALIAS,KeyProperties.PURPOSE_ENCRYPT|KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256).setRandomizedEncryptionRequired(true).build());
        return key=g.generateKey();
    }
    private static boolean listKey(String k){return "history".equals(k)||"bookmarks".equals(k);}
    private static ArrayList<String> entries(JSONObject obj,String k) throws Exception {
        if(!listKey(k))throw new IllegalArgumentException("Invalid list");
        JSONArray array=obj.getJSONArray(k);ArrayList<String> out=new ArrayList<>();
        for(int i=0;i<array.length();i++)out.add(array.getString(i));
        return out;
    }
    private void load() throws Exception {
        if(failed)throw new GeneralSecurityException("Journal unavailable");
        if(data!=null)return;
        try{
            String raw=prefs.getString(STORAGE,null);
            JSONObject next;
            if(raw!=null){
                if(!raw.startsWith(PREFIX))throw new GeneralSecurityException("Unknown journal format");
                next=new JSONObject(new String(SessionCipher.decrypt(key(false),Base64.decode(raw.substring(PREFIX.length()),Base64.NO_WRAP)),StandardCharsets.UTF_8));
                entries(next,"history");entries(next,"bookmarks");next.getJSONObject("titles");
                data=next;
                android.util.Log.i("AvroraJournal","Encrypted journal authenticated");
                return;
            }
            next=new JSONObject();
            for(String k:new String[]{"history","bookmarks"}){
                String legacy=prefs.getString(k,"");
                next.put(k,new JSONArray(legacy.isEmpty()?Collections.emptyList():Arrays.asList(legacy.split("\n"))));
            }
            JSONObject titles=new JSONObject();
            for(Map.Entry<String,?> entry:prefs.getAll().entrySet()){
                if(entry.getKey().startsWith("title:")&&entry.getValue() instanceof String)
                    titles.put(entry.getKey().substring(6),entry.getValue());
            }
            next.put("titles",titles);
            persist(next,true,true);
            android.util.Log.i("AvroraJournal","Journal migration saved");
        }catch(Exception e){failed=true;throw e;}
    }
    private void persist(JSONObject next,boolean migrating,boolean durable) throws Exception {
        String encoded=PREFIX+Base64.encodeToString(SessionCipher.encrypt(key(true),next.toString().getBytes(StandardCharsets.UTF_8)),Base64.NO_WRAP);
        SharedPreferences.Editor editor=prefs.edit().putString(STORAGE,encoded);
        if(migrating){
            editor.remove("history").remove("bookmarks");
            for(String k:prefs.getAll().keySet())if(k.startsWith("title:"))editor.remove(k);
        }
        if(durable){if(!editor.commit())throw new java.io.IOException("Journal write not saved");}
        else editor.apply();
        data=next;dirty=false;
    }
    // Legacy plaintext must migrate immediately. Only an already encrypted
    // snapshot can wait until the first layout or an earlier journal operation.
    boolean hasEncryptedSnapshot(){
        try{
            String raw=prefs.getString(STORAGE,null);
            return raw!=null&&raw.startsWith(PREFIX);
        }catch(RuntimeException e){return false;}
    }
    void initialize() throws Exception {load();}
    ArrayList<String> items(String k) throws Exception {load();return entries(data,k);}
    String title(String url,String fallback) throws Exception {load();return data.getJSONObject("titles").optString(url,fallback);}
    private JSONObject copy() throws Exception {
        load();
        // Copy the known schema without serializing and parsing the entire journal.
        JSONObject next=new JSONObject();
        next.put("history",new JSONArray(entries(data,"history")));
        next.put("bookmarks",new JSONArray(entries(data,"bookmarks")));
        JSONObject source=data.getJSONObject("titles"),titles=new JSONObject();
        Iterator<String> keys=source.keys();
        while(keys.hasNext()){String k=keys.next();titles.put(k,source.get(k));}
        next.put("titles",titles);
        return next;
    }
    boolean hasPendingVisits(){return dirty;}
    void flushVisits() throws Exception {
        if(dirty)persist(data,false,false);
    }
    private void prune(JSONObject next) throws Exception {
        Set<String> retained=new HashSet<>(entries(next,"history"));retained.addAll(entries(next,"bookmarks"));
        JSONObject titles=next.getJSONObject("titles");
        Iterator<String> keys=titles.keys();
        while(keys.hasNext())if(!retained.contains(keys.next()))keys.remove();
    }
    void replace(String k,List<String> values) throws Exception {
        if(!listKey(k))throw new IllegalArgumentException("Invalid list");
        JSONObject next=copy();next.put(k,new JSONArray(values));prune(next);persist(next,false,true);
    }
    boolean visit(String url,String title,boolean record) throws Exception {
        load();
        ArrayList<String> history=entries(data,"history");
        ArrayList<String> bookmarks=entries(data,"bookmarks");
        if(!record&&!bookmarks.contains(url))return false;
        String value=title==null?"":title.substring(0,Math.min(title.length(),512));
        boolean changeTitle=!value.isEmpty()&&!value.equals(data.getJSONObject("titles").optString(url,""));
        boolean reorder=record&&(history.isEmpty()||!url.equals(history.get(0)));
        if(!reorder&&!changeTitle)return false;
        JSONObject next=copy();
        if(reorder){history.remove(url);history.add(0,url);if(history.size()>200)history.remove(history.size()-1);next.put("history",new JSONArray(history));}
        if(changeTitle)next.getJSONObject("titles").put(url,value);
        prune(next);data=next;dirty=true;return true;
    }
}
