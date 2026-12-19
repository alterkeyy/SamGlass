# libxposed resolves this entry point by its binary name in META-INF/xposed/java_init.list.
-keep,allowoptimization class io.github.batterSamKeyboard.VoiceHook {
    public <init>();
    public void onPackageReady(io.github.libxposed.api.XposedModuleInterface$PackageReadyParam);
    public void onSystemServerStarting(io.github.libxposed.api.XposedModuleInterface$SystemServerStartingParam);
}
