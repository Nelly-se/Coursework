package edu.course.minispring;

/** 读取时生成的统计快照，不随装饰器后续计数变化，也不能由调用方修改。 */
public final class BeanAccessStats {

    private final long totalRequests;
    private final long successfulRequests;
    private final long failedRequests;

    // 由同包的统计装饰器创建，调用方只读取三个计数。
    BeanAccessStats(long totalRequests, long successfulRequests, long failedRequests) {
        this.totalRequests = totalRequests;
        this.successfulRequests = successfulRequests;
        this.failedRequests = failedRequests;
    }

    public long getTotalRequests() {
        return totalRequests;
    }

    public long getSuccessfulRequests() {
        return successfulRequests;
    }

    public long getFailedRequests() {
        return failedRequests;
    }
}
