package edu.course.demo.library;

/**
 * 图书业务现有的通知接口。邮件、短信等渠道都以本接口接入，
 * NoticeListener 只依赖本接口，切换渠道只需更换装配。
 */
public interface NoticeSender {

    /**
     * 发送一条通知。
     *
     * @throws NoticeSendException 渠道明确报告发送失败时抛出
     */
    void send(String recipient, String message);
}
