package edu.course.minispring;

/** 通过组合包装 BeanFactory，只统计经过本装饰器的获取请求。 */
public class MetricsBeanFactory implements BeanFactory {

    private final BeanFactory delegate;
    private long totalRequests;
    private long successfulRequests;
    private long failedRequests;

    public MetricsBeanFactory(BeanFactory delegate) {
        if (delegate == null) {
            throw new IllegalArgumentException("被包装的 BeanFactory 不能为空");
        }
        this.delegate = delegate;
    }

    @Override
    public Object getBean(String name) {
        totalRequests++;
        boolean successful = false;
        try {
            Object bean = delegate.getBean(name);
            successful = true;
            return bean;
        } finally {
            // 不捕获或包装获取异常，finally 只记录本次调用是否正常返回。
            if (successful) {
                successfulRequests++;
            } else {
                failedRequests++;
            }
        }
    }

    @Override
    public <T> T getBean(Class<T> requiredType) {
        totalRequests++;
        boolean successful = false;
        try {
            // 直接委托同一种入口，不能再调用本装饰器的名称入口而重复计数。
            T bean = delegate.getBean(requiredType);
            successful = true;
            return bean;
        } finally {
            if (successful) {
                successfulRequests++;
            } else {
                failedRequests++;
            }
        }
    }

    public BeanAccessStats getBeanAccessStats() {
        return new BeanAccessStats(totalRequests, successfulRequests, failedRequests);
    }
}
