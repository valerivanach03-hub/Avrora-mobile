#!/usr/bin/env python3
"""Exercise the actual Java integrity reader with a small host-side AssetManager stub."""
import pathlib
import subprocess
import tempfile

root = pathlib.Path(__file__).resolve().parents[2]
source = root / "app/src/main/java/com/avrora/mobile/SecurityAssets.java"
stub = """package android.content.res;
import java.io.*;
public class AssetManager {
    public final java.util.Map<String,byte[]> files = new java.util.HashMap<>();
    public InputStream open(String name) throws IOException {
        byte[] value = files.get(name);
        if (value == null) throw new FileNotFoundException(name);
        return new ByteArrayInputStream(value);
    }
}
"""
test = """package com.avrora.mobile;
import android.content.res.AssetManager;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
public class IntegrityTest {
    static void expectRejected(AssetManager a, String name) throws Exception {
        try {
            SecurityAssets.verifiedScript(a, name);
            throw new AssertionError("Invalid asset accepted: " + name);
        } catch (IOException expected) {}
    }
    public static void main(String[] args) throws Exception {
        AssetManager a = new AssetManager();
        String script = "shield_overlay.js";
        String manifest = "avrora-security-assets.properties";
        a.files.put(script, "abc".getBytes(StandardCharsets.UTF_8));
        a.files.put(manifest, (script + "=ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad" + System.lineSeparator()).getBytes(StandardCharsets.UTF_8));
        if (!"abc".equals(SecurityAssets.verifiedScript(a, script))) throw new AssertionError("Valid asset rejected");
        a.files.put(script, new byte[]{97, 98, 100});
        expectRejected(a, script);
        a.files.put(script, new byte[262145]);
        expectRejected(a, script);
        a.files.put(script, new byte[0]);
        expectRejected(a, script);
        a.files.remove(script);
        expectRejected(a, script);
        expectRejected(a, "../other.js");
        a.files.put(script, new byte[]{97, 98, 99});
        a.files.remove(manifest);
        expectRejected(a, script);
        System.out.println("Security asset tests passed: valid, changed, oversized, empty, missing, unknown, missing manifest");
    }
}
"""
with tempfile.TemporaryDirectory() as tmp:
    p = pathlib.Path(tmp)
    (p / "AssetManager.java").write_text(stub, encoding="utf-8")
    (p / "IntegrityTest.java").write_text(test, encoding="utf-8")
    subprocess.run(["javac", "-d", str(p), str(source), str(p / "AssetManager.java"), str(p / "IntegrityTest.java")], check=True)
    subprocess.run(["java", "-cp", str(p), "com.avrora.mobile.IntegrityTest"], check=True)
