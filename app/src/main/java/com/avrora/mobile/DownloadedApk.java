package com.avrora.mobile;

import android.app.DownloadManager;
import android.content.Context;
import android.content.pm.*;
import android.os.Build;
import android.os.ParcelFileDescriptor;
import java.io.*;
import java.security.MessageDigest;
import java.util.*;
import java.util.zip.ZipFile;

/** Inspect a private snapshot; Android's installer still makes the final signing decision. */
final class DownloadedApk {
    private static final long LIMIT=512L*1024*1024;
    static final class Result {
        final File file;
        final String packageName,version,fingerprint,sha256;
        final ApkSignerPolicy.Status status;
        Result(File file,String pkg,String version,String fingerprint,String sha256,ApkSignerPolicy.Status status){
            this.file=file;packageName=pkg;this.version=version;this.fingerprint=fingerprint;this.sha256=sha256;this.status=status;
        }
        void discard(){file.delete();}
    }
    static File directory(Context c)throws IOException{
        File dir=new File(c.getCacheDir(),"inspected-apks");
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException();
        return dir;
    }
    static boolean claimedApk(String title,String mime){
        return (title!=null&&title.toLowerCase(Locale.ROOT).endsWith(".apk"))||
            (mime!=null&&mime.split(";",2)[0].trim().equalsIgnoreCase("application/vnd.android.package-archive"));
    }
    private static Set<String> signers(PackageInfo info)throws Exception{
        Signature[] signatures=Build.VERSION.SDK_INT>=28?(info.signingInfo==null?null:info.signingInfo.getApkContentsSigners()):info.signatures;
        Set<String> result=new TreeSet<>();
        if(signatures!=null)for(Signature s:signatures)result.add(ApkSignerPolicy.hex(MessageDigest.getInstance("SHA-256").digest(s.toByteArray())));
        return result;
    }
    static Result inspect(Context c,DownloadManager manager,long id,boolean claimed)throws Exception{
        File dir=directory(c);
        File[] old=dir.listFiles();
        if(old!=null)for(File f:old)if(f.isFile()&&f.getName().matches("[0-9a-f-]{36}\\.apk")&&System.currentTimeMillis()-f.lastModified()>86400000L)f.delete();
        File file=new File(dir,UUID.randomUUID().toString()+".apk");
        boolean keep=false;
        try{
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            long size=0;
            try(InputStream in=new ParcelFileDescriptor.AutoCloseInputStream(manager.openDownloadedFile(id));OutputStream out=new BufferedOutputStream(new FileOutputStream(file))){
                byte[] buffer=new byte[65536];int n;
                while((n=in.read(buffer))!=-1){
                    if(n==0)continue;
                    if(size+n>LIMIT)throw new IOException("File too large");
                    hash.update(buffer,0,n);out.write(buffer,0,n);size+=n;
                }
            }
            boolean manifest;
            try(ZipFile zip=new ZipFile(file)){manifest=zip.getEntry("AndroidManifest.xml")!=null;}
            catch(IOException e){if(claimed)throw e;return null;}
            if(!manifest){if(claimed)throw new IOException("Invalid APK");return null;}
            PackageManager pm=c.getPackageManager();
            int flag=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
            PackageInfo candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flag);
            if(candidate==null||candidate.packageName==null)throw new IOException("Invalid APK");
            Set<String> candidateSigners=signers(candidate),installed=null;
            try{installed=signers(pm.getPackageInfo(candidate.packageName,flag));}
            catch(PackageManager.NameNotFoundException notVisible){}
            ApkSignerPolicy.Status status=ApkSignerPolicy.compare(candidateSigners,installed);
            if("com.avrora.mobile".equals(candidate.packageName)&&
                (candidateSigners.size()!=1||!candidateSigners.contains(AvroraUpdater.CERT)))status=ApkSignerPolicy.Status.DIFFERENT;
            Result result=new Result(file,candidate.packageName,candidate.versionName==null?"":candidate.versionName,
                android.text.TextUtils.join("\n",candidateSigners),ApkSignerPolicy.hex(hash.digest()),status);
            keep=true;return result;
        }finally{if(!keep)file.delete();}
    }
}
