package org.lingua.reader;

/** Reuse the per-sense breakdown slot so existing backups and sheet columns remain compatible. */
final class IdeaComparison {
    static final String TITLE="How the idea is expressed";
    static boolean valid(String value){
        String[] parts=value.split("~",-1);
        if(parts.length!=3)return false;
        for(String part:parts)if(part.trim().isEmpty()||part.trim().equals("-"))return false;
        return true;
    }
}
