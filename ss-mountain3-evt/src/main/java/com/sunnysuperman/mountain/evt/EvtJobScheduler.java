package com.sunnysuperman.mountain.evt;

import com.sunnysuperman.mountain.job.JobExecutorManager;
import com.sunnysuperman.mountain.job.executor.LoopJobExecutor;
import com.sunnysuperman.mountain.lang.pagination.PullPage;
import com.sunnysuperman.mountain.lang.pagination.PullPageRequest;
import com.sunnysuperman.mountain.lang.utils.Str;

import jakarta.annotation.PostConstruct;

/** 事件定时任务调度 **/
@SuppressWarnings({ "unchecked", "rawtypes" })
public class EvtJobScheduler {
    private EvtClassManager evtClassMananger;
    private EvtRepositoryManager evtRepositoryManager;
    private EvtConsumer evtConsumer;

    public EvtJobScheduler(EvtClassManager evtClassMananger, EvtRepositoryManager evtRepositoryManager,
            EvtConsumer evtConsumer) {
        super();
        this.evtClassMananger = evtClassMananger;
        this.evtRepositoryManager = evtRepositoryManager;
        this.evtConsumer = evtConsumer;
    }

    @PostConstruct
    public void init() {
        for (Class<?> clazz : evtClassMananger.getAll()) {
            EvtConf conf = clazz.getAnnotation(EvtConf.class);
            if (conf.jobDisabled()) {
                continue;
            }
            Class<? extends Evt> evtClass = (Class<? extends Evt>) clazz;
            String jobName = Str.isNotEmpty(conf.jobName()) ? conf.jobName() : conf.name() + "-event";
            EvtRepository repository = evtRepositoryManager.getRepository(evtClass);
            JobExecutorManager.add(new EvtJobExecutor(jobName, repository));
        }
    }

    private class EvtJobExecutor extends LoopJobExecutor {
        String jobName;
        EvtRepository repository;

        public EvtJobExecutor(String jobName, EvtRepository repository) {
            super();
            this.jobName = jobName;
            this.repository = repository;
        }

        @Override
        public String name() {
            return jobName;
        }

        @Override
        protected PullPage findForPullPage(PullPageRequest pageRequest) {
            return repository.findForPullPage(pageRequest);
        }

        @Override
        protected void doExecute(Object job) {
            evtConsumer.consume((Evt) job);
        }
    }
}
