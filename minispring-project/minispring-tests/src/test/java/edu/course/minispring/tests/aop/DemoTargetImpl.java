package edu.course.minispring.tests.aop;

import edu.course.minispring.Monitored;

import java.util.concurrent.atomic.AtomicInteger;

/** T09 用：greet 标 @Monitored，doWork 不标。 */
public class DemoTargetImpl implements DemoTarget {

    private final AtomicInteger greetCount = new AtomicInteger(0);

    @Override
    @Monitored
    public String greet(String name) {
        greetCount.incrementAndGet();
        return "hello, " + name;
    }

    @Override
    public void doWork() {
    }

    public int getGreetCount() {
        return greetCount.get();
    }
}
