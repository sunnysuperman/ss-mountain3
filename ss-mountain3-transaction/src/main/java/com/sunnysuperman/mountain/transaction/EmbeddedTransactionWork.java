package com.sunnysuperman.mountain.transaction;

/** 执行事务，并内嵌生成一个事务（内嵌事务没有事务前操作，可添加内嵌事务的事务后操作） **/
public abstract class EmbeddedTransactionWork implements TransactionAwareWork {
    TransactionAwareWork embedded;

    @Override
    public final void doTransaction() {
        embedded = doTransactionAndEmbed();
        if (embedded != null) {
            embedded.doTransaction();
        }
    }

    @Override
    public final void afterTransaction() {
        doAfterTransaction();
        if (embedded != null) {
            embedded.afterTransaction();
        }
    }

    protected abstract TransactionAwareWork doTransactionAndEmbed();

    protected void doAfterTransaction() {
        // nope
    }
}
