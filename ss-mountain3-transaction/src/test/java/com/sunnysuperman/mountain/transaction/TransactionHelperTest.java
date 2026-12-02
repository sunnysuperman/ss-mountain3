package com.sunnysuperman.mountain.transaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.AbstractPlatformTransactionManager;
import org.springframework.transaction.support.DefaultTransactionStatus;
import org.springframework.transaction.support.TransactionTemplate;

class TransactionHelperTest {
    @Test
    void runsAfterTransactionAfterOwnCommit() {
        List<String> events = new ArrayList<>();
        TransactionHelper helper = new TransactionHelper(
                new TransactionTemplate(new RecordingTransactionManager(events)));

        helper.doTransaction(recordingWork(events));

        assertEquals(List.of("before", "work", "commit", "after"), events);
    }

    @Test
    void waitsForOuterCommit() {
        List<String> events = new ArrayList<>();
        TransactionTemplate template = new TransactionTemplate(new RecordingTransactionManager(events));
        TransactionHelper helper = new TransactionHelper(template);

        template.execute(_ -> {
            helper.doTransaction(recordingWork(events));
            assertEquals(List.of("before", "work"), events);
            return null;
        });

        assertEquals(List.of("before", "work", "commit", "after"), events);
    }

    @Test
    void skipsAfterTransactionOnOuterRollback() {
        List<String> events = new ArrayList<>();
        TransactionTemplate template = new TransactionTemplate(new RecordingTransactionManager(events));
        TransactionHelper helper = new TransactionHelper(template);

        template.execute(status -> {
            helper.doTransaction(recordingWork(events));
            status.setRollbackOnly();
            return null;
        });

        assertEquals(List.of("before", "work", "rollback"), events);
    }

    @Test
    void skipsAfterTransactionWhenWorkFails() {
        List<String> events = new ArrayList<>();
        TransactionHelper helper = new TransactionHelper(
                new TransactionTemplate(new RecordingTransactionManager(events)));
        TransactionAwareWork work = new TransactionAwareWork() {
            @Override
            public void doTransaction() {
                events.add("work");
                throw new IllegalStateException("failed");
            }

            @Override
            public void afterTransaction() {
                events.add("after");
            }
        };

        assertThrows(IllegalStateException.class, () -> helper.doTransaction(work));

        assertEquals(List.of("work", "rollback"), events);
    }

    @Test
    void waitsForOuterCommitWithoutStartingTransaction() {
        List<String> events = new ArrayList<>();
        TransactionTemplate template = new TransactionTemplate(new RecordingTransactionManager(events));
        TransactionHelper helper = new TransactionHelper(template);

        template.execute(_ -> {
            helper.doWithoutStartingTransaction(recordingWork(events));
            assertEquals(List.of("before", "work"), events);
            return null;
        });

        assertEquals(List.of("before", "work", "commit", "after"), events);
    }

    @Test
    void skipsAfterTransactionWithoutStartingTransactionOnOuterRollback() {
        List<String> events = new ArrayList<>();
        TransactionTemplate template = new TransactionTemplate(new RecordingTransactionManager(events));
        TransactionHelper helper = new TransactionHelper(template);

        template.execute(status -> {
            helper.doWithoutStartingTransaction(recordingWork(events));
            status.setRollbackOnly();
            return null;
        });

        assertEquals(List.of("before", "work", "rollback"), events);
    }

    @Test
    void runsAfterTransactionImmediatelyWithoutActiveTransaction() {
        List<String> events = new ArrayList<>();
        TransactionHelper helper = new TransactionHelper(
                new TransactionTemplate(new RecordingTransactionManager(events)));

        helper.doWithoutStartingTransaction(recordingWork(events));

        assertEquals(List.of("before", "work", "after"), events);
    }

    private static TransactionAwareWork recordingWork(List<String> events) {
        return new TransactionAwareWork() {
            @Override
            public void beforeTransaction() {
                events.add("before");
            }

            @Override
            public void doTransaction() {
                events.add("work");
            }

            @Override
            public void afterTransaction() {
                events.add("after");
            }
        };
    }

    private static class RecordingTransactionManager extends AbstractPlatformTransactionManager {
        @Serial
        private static final long serialVersionUID = 1L;

        private final List<String> events;
        private final ThreadLocal<RecordingTransaction> current = new ThreadLocal<>();

        private RecordingTransactionManager(List<String> events) {
            this.events = events;
        }

        @Override
        protected Object doGetTransaction() {
            RecordingTransaction transaction = current.get();
            return transaction == null ? new RecordingTransaction() : transaction;
        }

        @Override
        protected boolean isExistingTransaction(Object transaction) {
            return ((RecordingTransaction) transaction).active;
        }

        @Override
        protected void doBegin(Object transaction, TransactionDefinition definition) {
            RecordingTransaction recordingTransaction = (RecordingTransaction) transaction;
            recordingTransaction.active = true;
            current.set(recordingTransaction);
        }

        @Override
        protected void doCommit(DefaultTransactionStatus status) {
            events.add("commit");
        }

        @Override
        protected void doRollback(DefaultTransactionStatus status) {
            events.add("rollback");
        }

        @Override
        protected void doCleanupAfterCompletion(Object transaction) {
            ((RecordingTransaction) transaction).active = false;
            current.remove();
        }
    }

    private static class RecordingTransaction {
        private boolean active;
    }
}
