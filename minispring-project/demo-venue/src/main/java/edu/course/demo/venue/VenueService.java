package edu.course.demo.venue;

import edu.course.minispring.Monitored;
import edu.course.minispring.Qualifier;

/**
 * 场地登记业务实现。
 *
 * 流程：保存记录 → 生成回执 → 通知负责人 → 返回回执。
 * reserve() 方法标注了 @Monitored，JDK 代理会为此方法挂上日志+计时两层拦截器。
 *
 * 构造器依赖：
 *   VenueStore               — 按类型匹配（只有一个候选）
 *   @Qualifier("emailNotice") NoticeSender — 按限定名称精确选择邮件通知实现
 *
 * 这些约定与分工.md L81、HANDOFF.md L98 保持一致。
 */
public class VenueService implements VenueOperations {

    private final VenueStore store;
    private final NoticeSender notice;

    public VenueService(VenueStore store, @Qualifier("emailNotice") NoticeSender notice) {
        if (store == null || notice == null) {
            throw new IllegalArgumentException("VenueStore 和 NoticeSender 不能为 null");
        }
        this.store = store;
        this.notice = notice;
    }

    @Override
    @Monitored
    public String reserve(String activityId, String room, String leader) {
        store.reserve(activityId, room);
        String receipt = "场地已登记:" + activityId + ":" + room;
        notice.send(leader, receipt);
        return receipt;
    }

    @Override
    public int getRegisteredCount() {
        return store.getRegisteredCount();
    }
}
