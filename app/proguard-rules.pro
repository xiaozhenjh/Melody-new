# Repackage classes into the default package to reduce the size of descriptors.
-repackageclasses

-keep class org.jaudiotagger.tag.** {
    public <init>(...);
}

-keep class ru.resodostudio.muzyakich.MainActivity { *; }

-keep class ru.resodostudio.muzyakich.core.media.service.cast.CastOptionsProvider {
    public <init>();
    *;
}

-keepclassmembers class ru.resodostudio.muzyakich.core.plugin.JsPluginEngine$NativeBridge {
    @android.webkit.JavascriptInterface <methods>;
}

-keepnames class * implements androidx.navigation3.runtime.NavKey
-keepclassmembers class * implements androidx.navigation3.runtime.NavKey {
    *** Companion;
    *** serializer(...);
}
