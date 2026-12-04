package edu.school21.cinema.config;

import edu.school21.cinema.interceptors.RequestIdentityInterceptor;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.validation.DefaultMessageCodesResolver;
import org.springframework.validation.MessageCodesResolver;
import org.springframework.validation.Validator;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.web.servlet.view.freemarker.FreeMarkerConfigurer;
import org.springframework.web.servlet.view.freemarker.FreeMarkerViewResolver;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Locale;
import java.util.Properties;

@org.springframework.context.annotation.Configuration
public class CinemaWebConfiguration implements WebMvcConfigurer {
    private final RequestIdentityInterceptor requestIdentityInterceptor;
    private final LocaleChangeInterceptor localeChangeInterceptor;
    private final LocalValidatorFactoryBean validator;
    private final MessageCodesResolver messageCodesResolver;

    public CinemaWebConfiguration(RequestIdentityInterceptor requestIdentityInterceptor,
                                  LocaleChangeInterceptor localeChangeInterceptor,
                                  LocalValidatorFactoryBean validator,
                                  MessageCodesResolver messageCodesResolver) {
        this.requestIdentityInterceptor = requestIdentityInterceptor;
        this.localeChangeInterceptor = localeChangeInterceptor;
        this.validator = validator;
        this.messageCodesResolver = messageCodesResolver;
    }

    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver();
        resolver.setCookieName("cinema-locale");
        resolver.setCookiePath("/");
        resolver.setCookieMaxAge(365 * 24 * 60 * 60);
        resolver.setCookieHttpOnly(true);
        resolver.setDefaultLocale(Locale.ENGLISH);
        return resolver;
    }

    @Bean(name = "messageSource")
    public MessageSource messageSource() {
        ReloadableResourceBundleMessageSource source = new ReloadableResourceBundleMessageSource();
        source.setBasename("classpath:messages");
        source.setDefaultEncoding("UTF-8");
        source.setFallbackToSystemLocale(false);
        source.setCacheSeconds(-1);
        return source;
    }

    @Bean
    public LocalValidatorFactoryBean localValidatorFactoryBean(MessageSource messageSource) {
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.setValidationMessageSource(messageSource);
        return validator;
    }

    @Bean
    public MessageCodesResolver messageCodesResolver() {
        DefaultMessageCodesResolver resolver = new DefaultMessageCodesResolver();
        resolver.setMessageCodeFormatter(DefaultMessageCodesResolver.Format.PREFIX_ERROR_CODE);
        return resolver;
    }

    @Bean
    public LocaleChangeInterceptor localeChangeInterceptor() {
        LocaleChangeInterceptor interceptor = new SupportedLocaleChangeInterceptor();
        interceptor.setParamName("lang");
        return interceptor;
    }

    @Bean
    public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
        configurer.setTemplateLoaderPath("classpath:/templates/");
        configurer.setDefaultEncoding("UTF-8");
        Properties settings = new Properties();
        settings.setProperty(freemarker.template.Configuration.INCOMPATIBLE_IMPROVEMENTS_KEY, "2.3.32");
        settings.setProperty(freemarker.template.Configuration.OUTPUT_FORMAT_KEY, "HTML");
        settings.setProperty(freemarker.template.Configuration.AUTO_ESCAPING_POLICY_KEY, "enable_if_default");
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
    public org.springframework.web.multipart.MultipartResolver multipartResolver() {
        return new org.springframework.web.multipart.support.StandardServletMultipartResolver();
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(requestIdentityInterceptor);
        registry.addInterceptor(localeChangeInterceptor);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/assets/**").addResourceLocations("classpath:/static/");
    }

    @Override
    public Validator getValidator() {
        return validator;
    }

    @Override
    public MessageCodesResolver getMessageCodesResolver() {
        return messageCodesResolver;
    }

    private static final class SupportedLocaleChangeInterceptor extends LocaleChangeInterceptor {
        @Override
        public boolean preHandle(javax.servlet.http.HttpServletRequest request,
                                 javax.servlet.http.HttpServletResponse response,
                                 Object handler) throws javax.servlet.ServletException {
            String language = request.getParameter("lang");
            if (language != null && !"en".equalsIgnoreCase(language) && !"fr".equalsIgnoreCase(language)) {
                try {
                    response.sendError(javax.servlet.http.HttpServletResponse.SC_BAD_REQUEST,
                            "Supported languages are en and fr.");
                } catch (java.io.IOException exception) {
                    throw new IllegalStateException("Could not reject the unsupported locale.", exception);
                }
                return false;
            }
            boolean handled = super.preHandle(request, response, handler);
            if (handled && language != null) {
                LocaleContextHolder.setLocale(Locale.forLanguageTag(language), true);
            }
            return handled;
        }
    }
}
