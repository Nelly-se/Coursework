package edu.course.demo.venue;

/** 场地登记业务对外接口。只有 reserve 方法需要 AOP 增强。 */
public interface VenueOperations {

    /**
     * 登记一次活动场地，返回 "场地已登记:activityId:room" 格式的回执。
     */
    String reserve(String activityId, String room, String leader);

    int getRegisteredCount();
}
