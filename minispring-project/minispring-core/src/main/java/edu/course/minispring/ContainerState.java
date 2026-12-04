package edu.course.minispring;

/** 容器的三个状态；关闭后不能再次启动或注册。 */
public enum ContainerState {
    NEW,
    RUNNING,
    CLOSED
}
