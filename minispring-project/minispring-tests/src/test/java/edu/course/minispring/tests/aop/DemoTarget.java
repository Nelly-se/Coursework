package edu.course.minispring.tests.aop;

/** 假目标业务接口，AOP 单元测试的代理实现会实现它。 */
public interface DemoTarget {
    String greet(String name);
    void doWork() throws Exception;
}
