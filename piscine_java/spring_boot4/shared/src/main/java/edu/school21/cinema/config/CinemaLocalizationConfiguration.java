package edu.school21.cinema.config;

import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.support.ReloadableResourceBundleMessageSource;
import org.springframework.validation.DefaultMessageCodesResolver;
import org.springframework.validation.MessageCodesResolver;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;
import org.springframework.web.servlet.i18n.LocaleChangeInterceptor;
import org.springframework.context.i18n.LocaleContextHolder;

import java.util.Locale;

@Configuration
public class CinemaLocalizationConfiguration {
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
