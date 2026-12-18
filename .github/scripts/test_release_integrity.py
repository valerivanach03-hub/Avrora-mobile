#!/usr/bin/env python3
"""Offline regression coverage for the APK metadata release gate."""
import unittest
from verify_release_integrity import verify_metadata, EXPECTED_PERMISSIONS

class ReleaseMetadataTest(unittest.TestCase):
    def setUp(self):
        self.badging = "package: name='com.avrora.mobile' versionCode='1255' versionName='1.0.20'\n"
        self.permissions = "\n".join("uses-permission: name='" + p + "'" for p in sorted(EXPECTED_PERMISSIONS))
        self.name = "Avrora-Mobile-1.0.20.apk"

    def test_reviewed_release(self):
        verify_metadata(self.badging, self.permissions, self.name, 1255)

    def test_unreviewed_permission(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging, self.permissions + "\nuses-permission: name='android.permission.READ_SMS'", self.name, 1255)

    def test_missing_permission(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging, "", self.name, 1255)

    def test_wrong_version(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging, self.permissions, self.name, 1256)

    def test_wrong_name(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging, self.permissions, "Avrora-Mobile-1.0.19.apk", 1255)

    def test_wrong_package(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging.replace("com.avrora.mobile", "com.example.app"), self.permissions, self.name, 1255)

    def test_debuggable(self):
        with self.assertRaises(ValueError):
            verify_metadata(self.badging + "application-debuggable\n", self.permissions, self.name, 1255)

if __name__ == "__main__":
    unittest.main()
