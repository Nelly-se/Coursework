package edu.course.demo.venue;

/** 场地业务的通知接口（demo-venue 自己定义，不与 demo-library 共用）。 */
public interface NoticeSender {
    void send(String recipient, String message);
}
