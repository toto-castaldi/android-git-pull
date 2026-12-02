# JGit creates its message bundles by reflection and fills their fields by name from .properties files.
-keep class * extends org.eclipse.jgit.nls.TranslationBundle {
    public <init>();
    public <fields>;
}
# JVM APIs missing on Android, used only by paths the app does not take (JMX, Kerberos/SPNEGO, ProcessHandle).
-dontwarn java.lang.ProcessHandle
-dontwarn java.lang.management.ManagementFactory
-dontwarn javax.management.**
-dontwarn org.ietf.jgss.**
