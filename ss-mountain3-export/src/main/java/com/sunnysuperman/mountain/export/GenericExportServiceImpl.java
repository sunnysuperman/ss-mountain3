package com.sunnysuperman.mountain.export;

import java.util.List;
import java.util.Map;
import java.util.concurrent.RejectedExecutionException;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.lang.exception.service.ArgumentServiceException;
import com.sunnysuperman.mountain.task.TaskHelper;

import jakarta.annotation.PostConstruct;

public class GenericExportServiceImpl implements GenericExportService {
    private static final Logger LOG = LoggerFactory.getLogger(GenericExportServiceImpl.class);

    private TaskHelper taskHelper;
    private GenericExportJobRepository genericExportJobRepository;
    private List<GenericExportJobExecutor> genericExportJobExecutors;

    private Map<String, GenericExportJobExecutor> genericExportJobExecutorMap;

    public GenericExportServiceImpl(TaskHelper taskHelper, GenericExportJobRepository genericExportJobRepository,
            List<GenericExportJobExecutor> genericExportJobExecutors) {
        super();
        this.taskHelper = taskHelper;
        this.genericExportJobRepository = genericExportJobRepository;
        this.genericExportJobExecutors = genericExportJobExecutors;
    }

    @PostConstruct
    public void init() {
        LOG.info(">>>[ss-mountain-export] Initializing export executors");
        if (genericExportJobExecutors == null || genericExportJobExecutors.isEmpty()) {
            LOG.info(">>>[ss-mountain-export] Initialized without export executors");
            return;
        }
        genericExportJobExecutorMap = genericExportJobExecutors.stream()
                .collect(Collectors.toMap(i -> i.module(), i -> i));
        LOG.info(">>>[ss-mountain-export] Initialized {} export executors", genericExportJobExecutorMap.size());
    }

    @Override
    public ExportJobView export(String module, Object params, String operator) {
        GenericExportJobExecutor executor = genericExportJobExecutorMap.get(module);
        if (executor == null) {
            throw new ArgumentServiceException("module");
        }
        // 保存任务
        GenericExportJob job = GenericExportJob.of(module, params, operator);
        genericExportJobRepository.insert(job);
        // 异步执行任务
        execute(() -> {
            try {
                executor.execute(job);
            } catch (Exception e) {
                LOG.error("[ss-mountain-export] Export job failed", e);
            }
        });
        // 返回任务ID和密钥
        return ExportJobView.forCreated(job);
    }

    @Override
    public ExportJobView getExportResult(String module, Long id, String secret) {
        GenericExportJob job = genericExportJobRepository.findById(id);
        if (job == null || !job.getSecret().equals(secret)) {
            return ExportJobView.forMissing(id);
        }
        return ExportJobView.of(job);
    }

    protected void execute(Runnable runnable) {
        if (!taskHelper.addTask(runnable)) {
            throw new RejectedExecutionException("Failed to submit export task");
        }
    }
}
