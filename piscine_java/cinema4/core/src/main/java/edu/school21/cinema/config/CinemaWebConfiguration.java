package edu.school21.cinema.config;

import edu.school21.cinema.interceptors.CsrfInterceptor;
import edu.school21.cinema.interceptors.RequestIdentityInterceptor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.multipart.MultipartResolver;
import org.springframework.web.multipart.support.StandardServletMultipartResolver;
import org.springframework.web.servlet.config.annotation.DefaultServletHandlerConfigurer;
import org.springframework.web.servlet.config.annotation.EnableWebMvc;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfigurer;
import org.springframework.web.servlet.view.freemarker.FreeMarkerViewResolver;

import java.util.Properties;

@Configuration
@EnableWebMvc
public class CinemaWebConfiguration implements WebMvcConfigurer {
    private final RequestIdentityInterceptor requestIdentityInterceptor;
    private final CsrfInterceptor csrfInterceptor;

    public CinemaWebConfiguration(RequestIdentityInterceptor requestIdentityInterceptor,
                                  CsrfInterceptor csrfInterceptor) {
        this.requestIdentityInterceptor = requestIdentityInterceptor;
        this.csrfInterceptor = csrfInterceptor;
    }

    @Bean
    public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
        configurer.setTemplateLoaderPath("classpath:/templates/");
        configurer.setDefaultEncoding("UTF-8");
        Properties settings = new Properties();
        settings.setProperty(freemarker.template.Configuration.INCOMPATIBLE_IMPROVEMENTS_KEY, "2.3.32");
        settings.setProperty(freemarker.template.Configuration.OUTPUT_FORMAT_KEY, "HTML");
        settings.setProperty(freemarker.template.Configuration.AUTO_ESCAPING_POLICY_KEY,
                "enable_if_default");
        settings.setProperty("template_exception_handler", "rethrow");
        configurer.setFreemarkerSettings(settings);
        return configurer;
    }

    @Bean
    public FreeMarkerViewResolver freeMarkerViewResolver() {
        FreeMarkerViewResolver resolver = new FreeMarkerViewResolver();
        resolver.setPrefix("");
        resolver.setSuffix(".ftl");
        resolver.setContentType("text/html;charset=UTF-8");
        resolver.setExposeRequestAttributes(true);
        resolver.setExposeSessionAttributes(true);
        resolver.setCache(false);
        return resolver;
    }

    @Bean(name = "multipartResolver")
    public MultipartResolver multipartResolver() {
        return new StandardServletMultipartResolver();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestIdentityInterceptor);
        registry.addInterceptor(csrfInterceptor);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**").addResourceLocations("classpath:/static/");
    }

    @Override
    public void configureDefaultServletHandling(DefaultServletHandlerConfigurer configurer) {
        configurer.enable();
    }
}
