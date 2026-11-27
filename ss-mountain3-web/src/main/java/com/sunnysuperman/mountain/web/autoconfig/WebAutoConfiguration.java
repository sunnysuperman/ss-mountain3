package com.sunnysuperman.mountain.web.autoconfig;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Import;

@AutoConfiguration
@Import({ WebValidationAutoConfiguration.class, WebCrossDomainAutoConfiguration.class })
public class WebAutoConfiguration {

}
