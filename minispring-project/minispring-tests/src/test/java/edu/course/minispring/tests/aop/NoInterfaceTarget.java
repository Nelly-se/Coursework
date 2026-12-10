package edu.course.minispring.tests.aop;

import edu.course.minispring.Monitored;

/** 无接口 + @Monitored 测试用。 */
public class NoInterfaceTarget {
    @Monitored
    public void doWork() {
    }
}
