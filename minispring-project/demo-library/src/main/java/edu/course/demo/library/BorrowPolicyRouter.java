package edu.course.demo.library;

/**
 * 按请求身份每次选择对应策略对象。
 * 学生与教师策略作为可替换策略对象持有，不在业务主流程中写死天数。
 */
public class BorrowPolicyRouter {

    private final BorrowPolicy studentPolicy;
    private final BorrowPolicy teacherPolicy;

    public BorrowPolicyRouter() {
        this.studentPolicy = new StudentBorrowPolicy();
        this.teacherPolicy = new TeacherBorrowPolicy();
    }

    public BorrowPolicy select(PatronType type) {
        if (type == null) {
            throw new IllegalArgumentException("patronType 不能为 null");
        }
        return switch (type) {
            case STUDENT -> studentPolicy;
            case TEACHER -> teacherPolicy;
        };
    }
}
