package com.avrora.mobile;

import java.util.*;

/** Compare complete sets of current signer fingerprints, not certificate names. */
final class ApkSignerPolicy {
    enum Status { MATCH, DIFFERENT, UNKNOWN, INVALID }
    static boolean valid(Set<String> digests){
        if(digests==null||digests.isEmpty())return false;
        for(String digest:digests)if(digest==null||!digest.matches("[a-f0-9]{64}"))return false;
        return true;
    }
    static Status compare(Set<String> candidate,Set<String> installed){
        if(!valid(candidate))return Status.INVALID;
        if(installed==null)return Status.UNKNOWN;
        if(!valid(installed))return Status.INVALID;
        return candidate.equals(installed)?Status.MATCH:Status.DIFFERENT;
    }
    static String hex(byte[] bytes){
        StringBuilder result=new StringBuilder(bytes.length*2);
        for(byte b:bytes){int n=b&255;result.append("0123456789abcdef".charAt(n>>>4)).append("0123456789abcdef".charAt(n&15));}
        return result.toString();
    }
}
