package com.hms.testing;

import org.mockito.Mockito;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AssignableTypeFilter;
import org.springframework.data.repository.Repository;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * Registers a Mockito mock for every Spring Data repository interface on the classpath.
 *
 * <p>The {@code test} profile excludes JPA/Flyway/DataSource auto-configuration, so repository
 * proxies and a {@link JdbcTemplate} do not exist. This post-processor keeps the database-less
 * application context test scalable as new modules, repositories and JDBC-backed infrastructure
 * components are added.</p>
 */
public class RepositoryMockRegistrar implements BeanFactoryPostProcessor {

    @Override
    public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
        if (!beanFactory.containsBeanDefinition("jdbcTemplate")) {
            beanFactory.registerSingleton("jdbcTemplate", Mockito.mock(JdbcTemplate.class));
        }
        ClassPathScanningCandidateComponentProvider scanner =
                new ClassPathScanningCandidateComponentProvider(false) {
                    @Override
                    protected boolean isCandidateComponent(AnnotatedBeanDefinition beanDefinition) {
                        return beanDefinition.getMetadata().isInterface()
                                && beanDefinition.getMetadata().isIndependent();
                    }
                };
        scanner.addIncludeFilter(new AssignableTypeFilter(Repository.class));
        for (BeanDefinition candidate : scanner.findCandidateComponents("com.hms")) {
            String className = candidate.getBeanClassName();
            if (className == null) {
                continue;
            }
            try {
                Class<?> repositoryType = Class.forName(className);
                if (repositoryType.isInterface()) {
                    beanFactory.registerSingleton("mock" + repositoryType.getSimpleName(),
                            Mockito.mock(repositoryType));
                }
            } catch (ClassNotFoundException ignored) {
                // Not on the runtime classpath; skip.
            }
        }
    }
}
