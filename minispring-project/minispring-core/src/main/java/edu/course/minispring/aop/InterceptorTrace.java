package edu.course.minispring.aop;

import java.util.ArrayList;
import java.util.List;

/** 线程内的拦截器轨迹记录器，生产路径不启用（无调用即零成本）。 */
public final class InterceptorTrace {

    private static final ThreadLocal<List<String>> TRACE = new ThreadLocal<>();

    private InterceptorTrace() {
    }

    public static void startCapture() {
        TRACE.set(new ArrayList<>());
    }

    public static void record(String event) {
        List<String> current = TRACE.get();
        if (current != null) {
            current.add(event);
        }
    }

    public static List<String> stopCapture() {
        List<String> result = TRACE.get();
        TRACE.remove();
        return result;
    }
}
