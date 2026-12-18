package com.avrora.mobile;
import java.util.*;
public final class ApkSignerPolicyTest {
    static void check(ApkSignerPolicy.Status expected,Set<String> candidate,Set<String> installed){
        if(ApkSignerPolicy.compare(candidate,installed)!=expected)throw new AssertionError(expected);
    }
    public static void main(String[] args){
        String a="a".repeat(64),b="b".repeat(64),c="c".repeat(64);
        check(ApkSignerPolicy.Status.MATCH,Set.of(a),Set.of(a));
        check(ApkSignerPolicy.Status.MATCH,Set.of(a,b),Set.of(b,a));
        check(ApkSignerPolicy.Status.DIFFERENT,Set.of(a),Set.of(b));
        check(ApkSignerPolicy.Status.DIFFERENT,Set.of(a,b),Set.of(a));
        check(ApkSignerPolicy.Status.DIFFERENT,Set.of(a,b),Set.of(a,c));
        check(ApkSignerPolicy.Status.UNKNOWN,Set.of(a),null);
        check(ApkSignerPolicy.Status.INVALID,Set.of(),null);
        check(ApkSignerPolicy.Status.INVALID,null,Set.of(a));
        check(ApkSignerPolicy.Status.INVALID,Set.of("not-a-hash"),Set.of(a));
        check(ApkSignerPolicy.Status.INVALID,Set.of(a),Set.of());
        check(ApkSignerPolicy.Status.INVALID,Set.of(a),Set.of("invalid"));
        if(!"00017f80ff".equals(ApkSignerPolicy.hex(new byte[]{0,1,127,(byte)128,(byte)255})))throw new AssertionError("hex");
        System.out.println("APK signer policy tests passed");
    }
}
