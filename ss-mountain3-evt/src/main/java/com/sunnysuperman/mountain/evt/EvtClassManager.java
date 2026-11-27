package com.sunnysuperman.mountain.evt;

import java.util.HashSet;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.sunnysuperman.mountain.boot.BootProperties;
import com.sunnysuperman.mountain.job.JobUtils;
import com.sunnysuperman.mountain.lang.utils.Obj;
import com.sunnysuperman.mountain.lang.utils.Types;

import jakarta.annotation.PostConstruct;

public class EvtClassManager {
    private static final Logger LOG = LoggerFactory.getLogger(EvtClassManager.class);

    private EvtProperties evtProperties;
    private BootProperties bootProperties;
    private Set<Class<?>> classes;

    public EvtClassManager(EvtProperties evtProperties, BootProperties bootProperties) {
        super();
        this.evtProperties = evtProperties;
        this.bootProperties = bootProperties;
    }

    @PostConstruct
    public void init() {
        String[] packages = Obj.or(evtProperties.getScanPackages(), bootProperties.getScanPackages());
        classes = Types.findTypesAnnotatedWith(packages, EvtConf.class);
        Set<String> names = HashSet.newHashSet(classes.size());
        for (Class<?> clazz : classes) {
            EvtConf conf = clazz.getAnnotation(EvtConf.class);
            try {
                validate(conf, names);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Event " + clazz + " error: " + ex.getMessage());
            }
        }
        names.clear();
        LOG.info(">>>[ss-mountain-evt] Initialized event classes: {}", classes.size());
    }

    public Set<Class<?>> getAll() {
        return classes;
    }

    private void validate(EvtConf conf, Set<String> names) {
        String name = conf.name();
        if (!JobUtils.isValidJobName(name)) {
            throw new IllegalArgumentException("Bad job name");
        }
        if (name.indexOf("event") >= 0) {
            LOG.warn("[ss-mountain-evt] Event name should not contain 'event' !!!!!!");
        }
        if (!names.add(name)) {
            throw new IllegalArgumentException("Duplicate event name '" + name + "'");
        }
        if (conf.consumeTimeoutInSeconds() <= 0) {
            throw new IllegalArgumentException("consumeTimeoutInSeconds should > 0");
        }
    }
}
