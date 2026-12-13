package edu.course.demo.library;

import java.util.ArrayList;
import java.util.List;

/** 内存借阅记录存储；仅成功借阅时追加。 */
public class BorrowRecordStore {

    private final List<BorrowRecord> records = new ArrayList<>();

    public void add(BorrowRecord record) {
        if (record == null) {
            throw new IllegalArgumentException("record 不能为 null");
        }
        records.add(record);
    }

    public int size() {
        return records.size();
    }

    public List<BorrowRecord> snapshot() {
        return List.copyOf(records);
    }
}
