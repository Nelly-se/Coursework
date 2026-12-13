package edu.course.demo.library;

/** 学生借阅策略：14 天。 */
public class StudentBorrowPolicy implements BorrowPolicy {

    @Override
    public int loanDays() {
        return 14;
    }
}
