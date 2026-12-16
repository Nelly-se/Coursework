package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/**
 * 审计监听器：为每次借阅成功追加一条内存审计记录。
 * 与通知监听器相互独立，二者都不被借阅主流程直接调用。
 */
public class AuditListener implements BorrowEventListener {

    private final List<String> entries = new ArrayList<>();

    @Override
    public void onBorrowSucceeded(BorrowSucceededEvent event) {
        entries.add(buildEntry(event));
    }

    /** 审计记录格式：BORROW borrower=… book=… type=… days=…。 */
    public static String buildEntry(BorrowSucceededEvent event) {
        return "BORROW borrower=" + event.getBorrowerId()
                + " book=" + event.getBookId()
                + " type=" + event.getPatronType()
                + " days=" + event.getLoanDays();
    }

    public int getReceivedCount() {
        return entries.size();
    }

    public List<String> getEntries() {
        return List.copyOf(entries);
    }
}
