package com.scolock.BE_SCOLOCK.global.config.guest;

import com.scolock.BE_SCOLOCK.BeScolockApplication;
import com.scolock.BE_SCOLOCK.domain.user.entity.User;
import com.scolock.BE_SCOLOCK.domain.user.repository.UserRepository;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.FilterType;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;
import org.springframework.orm.jpa.persistenceunit.ManagedClassNameFilter;

@Configuration(proxyBeanMethods = false)
@EnableJpaRepositories(
        basePackageClasses = BeScolockApplication.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = UserRepository.class))
public class GuestPersistenceConfig {

    @Bean
    ManagedClassNameFilter guestManagedClassFilter() {
        return className -> !User.class.getName().equals(className);
    }
}
