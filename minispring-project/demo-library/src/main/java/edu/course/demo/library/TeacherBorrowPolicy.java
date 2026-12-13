package edu.course.demo.library;

/** 教师借阅策略：30 天。 */
public class TeacherBorrowPolicy implements BorrowPolicy {

    @Override
    public int loanDays() {
        return 30;
    }
}
