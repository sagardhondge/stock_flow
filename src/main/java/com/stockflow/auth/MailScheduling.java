package com.stockflow.auth;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

@Configuration
@EnableScheduling
@ConditionalOnProperty(name="stockflow.mail.scheduler-enabled",havingValue="true",matchIfMissing=true)
class MailScheduling {}
