-keep class com.github.luben.zstd.** { *; }
-dontwarn com.github.luben.zstd.**

# Optional desktop/OSGi/compression SPI classes referenced by commons-compress, zip4j, xz
-dontwarn org.apache.commons.compress.**
-dontwarn org.brotli.**
-dontwarn org.osgi.**
-dontwarn javax.naming.**
-dontwarn java.lang.management.**
-dontwarn java.beans.**
-dontwarn net.lingala.zip4j.**
-dontwarn org.tukaani.xz.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement
