# Production R8 configuration. Keep Android manifest and library consumer rules.
# Repackage eligible classes to the default package, shortening DEX identifiers.
-repackageclasses
# Keep stack traces retraceable without exposing original source filenames.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile
