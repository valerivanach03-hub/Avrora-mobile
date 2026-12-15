package com.avrora.mobile;

/** Bounded, plain-text release descriptions; never render remote HTML or links. */
final class ReleaseNotes {
    static final int LIMIT=6000;
    private ReleaseNotes(){}
    // The surrounding panel already renders the version and "Что нового".
    static String description(String raw){
        String notes=plain(raw);
        int newline=notes.indexOf('\n');
        if(newline>=0&&notes.substring(0,newline).matches("Avrora Mobile [0-9]+\\.[0-9]+\\.[0-9]+ — .+"))
            notes=notes.substring(newline+1).trim();
        if(notes.equals("Что нового"))return "";
        if(notes.startsWith("Что нового\n"))notes=notes.substring("Что нового\n".length()).trim();
        return notes;
    }
    static String plain(String raw){
        if(raw==null||raw.isEmpty())return "";
        StringBuilder out=new StringBuilder(Math.min(raw.length(),LIMIT));
        boolean shortened=false;
        for(int i=0;i<raw.length();){
            int cp=raw.codePointAt(i);i+=Character.charCount(cp);
            if(cp=='\r'){if(i<raw.length()&&raw.charAt(i)=='\n')i++;cp='\n';}
            if(cp=='\t')cp=' ';
            if(cp!='\n'&&(Character.isISOControl(cp)||Character.getType(cp)==Character.FORMAT))continue;
            if(out.length()+Character.charCount(cp)>LIMIT){shortened=true;break;}
            out.appendCodePoint(cp);
        }
        String notes=out.toString().trim();
        if(notes.isEmpty())return "";
        return shortened?notes+"\n…":notes;
    }
}
