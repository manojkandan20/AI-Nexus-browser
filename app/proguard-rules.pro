# Release builds keep minify off for now. If you turn it on, keep the Anthropic SDK and Jackson models.
-keep class com.anthropic.** { *; }
-keep class com.fasterxml.jackson.** { *; }
-dontwarn **
