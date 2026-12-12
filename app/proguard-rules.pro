# Minimal ProGuard rules; Compose artifacts ship their own consumer-rules.pro.
# Add only targeted keeps here if R8 missing_rules.txt reports a reflective consumer.

# JNI: libtoold.so resolves methods by fully-qualified class + method name
# (Java_com_shado_localai_tools_ToolDaemon_native*). R8 must not rename
# the class or its native methods, or the daemon fails to link at runtime.
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.shado.localai.tools.ToolDaemon { *; }

# PdfBox-Android references Gemalto's optional JPEG2000 codec (JPXFilter)
# which is not bundled; JPEG2000 PDFs fall back gracefully without it.
-dontwarn com.gemalto.jp2.**
