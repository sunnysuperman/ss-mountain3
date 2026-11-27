package com.sunnysuperman.mountain.transaction;

/**
 * 事务内容
 */
public interface TransactionAwareWork {
    /**
     * 执行事务之前(如:生成对象)，如果发生异常将中断后续操作(如需静默可自行捕获方法内异常)
     */
    default void beforeTransaction() {
        // nope
    }

    /**
     * 执行事务(如:保存对象)
     */
    void doTransaction();

    /**
     * 执行事务之后(如:清缓存,发布事件等)，如果发生异常将中断后续操作(如需静默可自行捕获方法内异常)
     */
    default void afterTransaction() {
        // nope
    }
}
