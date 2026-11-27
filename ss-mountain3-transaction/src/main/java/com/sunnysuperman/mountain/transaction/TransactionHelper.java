package com.sunnysuperman.mountain.transaction;

import java.util.List;

import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.sunnysuperman.mountain.lang.exception.Exceptions;

/** 事务助手 **/
public class TransactionHelper {
    private final TransactionTemplate transactionTemplate;

    public TransactionHelper(TransactionTemplate transactionTemplate) {
        super();
        this.transactionTemplate = transactionTemplate;
    }

    public void doTransaction(TransactionAwareWork... works) {
        TransactionAwareWork[] snapshot = works.clone();
        beforeTransaction(snapshot);

        MyTransactionCallback callback = new MyTransactionCallback(snapshot);
        transactionTemplate.execute(callback);
        Throwable exception = callback.getException();
        if (exception != null) {
            throw Exceptions.wrapRuntimeException(exception);
        }
    }

    public void doTransaction(List<? extends TransactionAwareWork> works) {
        doTransaction(works.toArray(TransactionAwareWork[]::new));
    }

    /**
     * 不主动开启事务；若当前已有事务，则在其提交后执行事务后操作。
     */
    public void doWithoutStartingTransaction(TransactionAwareWork... works) {
        TransactionAwareWork[] snapshot = works.clone();
        beforeTransaction(snapshot);

        for (TransactionAwareWork work : snapshot) {
            if (work != null) {
                try {
                    work.doTransaction();
                } catch (Exception e) {
                    throw Exceptions.wrapRuntimeException(e);
                }
            }
        }

        afterCommitOrNow(snapshot);
    }

    public void doWithoutStartingTransaction(List<? extends TransactionAwareWork> works) {
        doWithoutStartingTransaction(works.toArray(TransactionAwareWork[]::new));
    }

    private void beforeTransaction(TransactionAwareWork[] works) {
        for (TransactionAwareWork work : works) {
            if (work != null) {
                try {
                    work.beforeTransaction();
                } catch (Exception e) {
                    throw Exceptions.wrapRuntimeException(e);
                }
            }
        }
    }

    private static void afterCommitOrNow(TransactionAwareWork[] works) {
        // 如果没有实际事务，直接执行事务后操作
        if (!TransactionSynchronizationManager.isActualTransactionActive()) {
            afterTransaction(works);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                afterTransaction(works);
            }
        });
    }

    private static void afterTransaction(TransactionAwareWork[] works) {
        for (TransactionAwareWork work : works) {
            if (work != null) {
                try {
                    work.afterTransaction();
                } catch (Exception e) {
                    // 如果事务后操作发生异常，抛出异常，中断后续的事务后操作
                    throw Exceptions.wrapRuntimeException(e);
                }
            }
        }
    }

    private static class MyTransactionCallback implements TransactionCallback<Void> {
        private TransactionAwareWork[] works;
        private Throwable exception;

        public MyTransactionCallback(TransactionAwareWork[] works) {
            super();
            this.works = works;
        }

        @Override
        public Void doInTransaction(TransactionStatus status) {
            try {
                for (TransactionAwareWork work : works) {
                    if (work != null) {
                        work.doTransaction();
                    }
                }
                afterCommitOrNow(works);
                return null;
            } catch (Exception t) {
                exception = t;
                status.setRollbackOnly();
                return null;
            }
        }

        public Throwable getException() {
            return exception;
        }
    }
}
