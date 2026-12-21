package com.eloader.agent;

import java.lang.instrument.Instrumentation;

public final class ELoaderAgent {
    private ELoaderAgent() {}

    public static void premain(String agentArgs, Instrumentation inst) {
        inst.addTransformer(new HookTransformer(), false);
        System.out.println("[E-Loader] 钩子代理已经挂上 JVM（premain）");
    }
}
