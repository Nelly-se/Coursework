package edu.course.demo.library;

/**
 * 通知监听器：借阅成功后通过 NoticeSender 告知借阅者。
 *
 * 只依赖 NoticeSender 接口。使用邮件还是短信由装配决定（见 LibraryAssembly），
 * 切换渠道不修改本类。收件人使用事件中的借阅者标识。
 */
public class NoticeListener implements BorrowEventListener {

    private final NoticeSender noticeSender;
    private int receivedCount;

    public NoticeListener(NoticeSender noticeSender) {
        if (noticeSender == null) {
            throw new IllegalArgumentException("NoticeSender 不能为 null");
        }
        this.noticeSender = noticeSender;
    }

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        receivedCount++;
        noticeSender.send(event.getBorrowerId(), buildMessage(event));
    }

    /** 通知内容格式：借阅成功:图书标识，借期N天。 */
    public static String buildMessage(BorrowSucceededEvent event) {
        return "借阅成功:" + event.getBookId() + "，借期" + event.getLoanDays() + "天";
    }

    public int getReceivedCount() {
        return receivedCount;
    }
}
