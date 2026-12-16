package edu.course.minispring.tests;

import edu.course.minispring.Monitored;
import edu.course.minispring.aop.InterceptorTrace;
import edu.course.minispring.aop.ProxyFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** 验证真实代理调用的耗时输出、异常传播及原有责任链顺序。 */
class TimingInterceptorTest {

    private ByteArrayOutputStream output;
    private PrintStream originalOutput;
    private PrintStream capturedOutput;

    @BeforeEach
    void captureOutput() {
        output = new ByteArrayOutputStream();
        originalOutput = System.out;
        capturedOutput = new PrintStream(output, true, StandardCharsets.UTF_8);
        System.setOut(capturedOutput);
    }

    @AfterEach
    void restoreOutputAndTrace() {
        System.setOut(originalOutput);
        capturedOutput.close();
        InterceptorTrace.stopCapture();
    }

    @Test
    void successfulCallMeasuresTargetAndKeepsChainOrder() {
        TimedTarget target = new TimedTarget();
        TimedOperations proxy = (TimedOperations) ProxyFactory.wrapIfNecessary(target);
        InterceptorTrace.startCapture();

        long callStartNanos = System.nanoTime();
        String result = proxy.succeed();
        long fullCallNanos = System.nanoTime() - callStartNanos;

        long elapsedNanos = readElapsedNanos(output.toString(StandardCharsets.UTF_8).strip(), "succeed");
        assertEquals("ok", result);
        assertEquals(1, target.successfulCalls);
        assertEquals(49_995_000, target.workResult);
        // 测量应覆盖目标内部工作，并位于整个代理调用的时间范围内，不依赖固定耗时阈值。
        assertTrue(elapsedNanos >= target.targetWorkNanos);
        assertTrue(elapsedNanos <= fullCallNanos);
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                InterceptorTrace.stopCapture());
    }

    @Test
    void exceptionalCallStillMeasuresAndPropagatesSameException() {
        TimedTarget target = new TimedTarget();
        TimedOperations proxy = (TimedOperations) ProxyFactory.wrapIfNecessary(target);
        InterceptorTrace.startCapture();

        IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> proxy.fail());

        long elapsedNanos = readElapsedNanos(output.toString(StandardCharsets.UTF_8).strip(), "fail");
        assertSame(target.failure, thrown);
        assertEquals(1, target.failedCalls);
        assertTrue(elapsedNanos >= target.targetWorkNanos);
        assertEquals(List.of("log-enter", "timer-start", "target", "timer-end", "log-exit"),
                InterceptorTrace.stopCapture());
    }

    @Test
    void unmonitoredMethodDoesNotProduceTimingOutput() {
        TimedTarget target = new TimedTarget();
        TimedOperations proxy = (TimedOperations) ProxyFactory.wrapIfNecessary(target);
        InterceptorTrace.startCapture();

        proxy.unmonitored();

        assertEquals(1, target.unmonitoredCalls);
        assertEquals("", output.toString(StandardCharsets.UTF_8));
        assertTrue(InterceptorTrace.stopCapture().isEmpty());
    }

    @Test
    void repeatedCallsProduceOneMeasurementPerCall() {
        TimedTarget target = new TimedTarget();
        TimedOperations proxy = (TimedOperations) ProxyFactory.wrapIfNecessary(target);

        proxy.succeed();
        proxy.succeed();

        String[] lines = output.toString(StandardCharsets.UTF_8).strip().split("\\R");
        assertEquals(2, target.successfulCalls);
        assertEquals(2, lines.length);
        readElapsedNanos(lines[0], "succeed");
        readElapsedNanos(lines[1], "succeed");
    }

    @Test
    void timingIsObservableWithoutEnablingTraceCapture() {
        TimedTarget target = new TimedTarget();
        TimedOperations proxy = (TimedOperations) ProxyFactory.wrapIfNecessary(target);

        assertEquals("ok", proxy.succeed());

        long elapsedNanos = readElapsedNanos(output.toString(StandardCharsets.UTF_8).strip(), "succeed");
        assertTrue(elapsedNanos >= target.targetWorkNanos);
        assertEquals(1, target.successfulCalls);
    }

    private long readElapsedNanos(String line, String methodName) {
        String prefix = "elapsed " + methodName + ": ";
        String suffix = " ns";
        assertTrue(line.startsWith(prefix), "输出应包含实际执行的方法名");
        assertTrue(line.endsWith(suffix), "输出应明确纳秒单位");
        long elapsedNanos = Long.parseLong(line.substring(prefix.length(), line.length() - suffix.length()));
        assertTrue(elapsedNanos >= 0, "耗时不能为负数");
        return elapsedNanos;
    }

    public interface TimedOperations {
        String succeed();

        void fail();

        void unmonitored();
    }

    public static class TimedTarget implements TimedOperations {
        private final IllegalStateException failure = new IllegalStateException("timed target failure");
        private int successfulCalls;
        private int failedCalls;
        private int unmonitoredCalls;
        private int workResult;
        private long targetWorkNanos;

        @Override
        @Monitored
        public String succeed() {
            successfulCalls++;
            InterceptorTrace.record("target");
            performWork();
            return "ok";
        }

        @Override
        @Monitored
        public void fail() {
            failedCalls++;
            InterceptorTrace.record("target");
            performWork();
            throw failure;
        }

        @Override
        public void unmonitored() {
            unmonitoredCalls++;
        }

        private void performWork() {
            long startNanos = System.nanoTime();
            int sum = 0;
            for (int i = 0; i < 10_000; i++) {
                sum += i;
            }
            workResult = sum;
            targetWorkNanos = System.nanoTime() - startNanos;
        }
    }
}
