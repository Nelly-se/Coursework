package edu.course.minispring.tests.aop;

import edu.course.minispring.Monitored;

/** T10 用：两个方法都标 @Monitored，抛运行时异常。 */
public class ExceptionTargetImpl implements DemoTarget {

    public static class BoomException extends RuntimeException {
        public BoomException(String msg) { super(msg); }
    }

    @Override
    @Monitored
    public String greet(String name) {
        throw new BoomException("kaboom for " + name);
    }

    @Override
    @Monitored
    public void doWork() throws Exception {
        throw new BoomException("kaboom in doWork");
    }
}
