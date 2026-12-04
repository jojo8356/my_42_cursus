package edu.school21.cinema.config;

import edu.school21.cinema.services.CinemaUserDetails;
import edu.school21.cinema.services.CinemaUserDetailsService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.security.web.authentication.rememberme.JdbcTokenRepositoryImpl;
import org.springframework.security.web.authentication.rememberme.PersistentTokenRepository;

import javax.sql.DataSource;

@Configuration
@EnableWebSecurity
public class CinemaSecurityConfiguration {
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    public AuthenticationSuccessHandler roleAwareAuthenticationSuccessHandler() {
        return (request, response, authentication) -> {
            Object principal = authentication.getPrincipal();
            String destination = principal instanceof CinemaUserDetails
                    && ((CinemaUserDetails) principal).isAdministrator()
                    ? "/admin/panel/halls" : "/profile";
            response.sendRedirect(request.getContextPath() + destination);
        };
    }

    @Bean
    public PersistentTokenRepository persistentTokenRepository(DataSource dataSource) {
        JdbcTokenRepositoryImpl repository = new JdbcTokenRepositoryImpl();
        repository.setDataSource(dataSource);
        return repository;
    }

    @Bean
    public SecurityFilterChain cinemaSecurityFilterChain(
            HttpSecurity http,
            PersistentTokenRepository persistentTokenRepository,
            CinemaUserDetailsService userDetailsService,
            AuthenticationSuccessHandler roleAwareAuthenticationSuccessHandler,
            @Value("${cinema.security.remember-me-key:development-only-change-this-key}") String rememberMeKey,
            @Value("${cinema.security.remember-me-seconds:1209600}") int rememberMeSeconds) throws Exception {
        http.authorizeRequests()
                .antMatchers("/assets/**", "/favicon.ico", "/error", "/signIn", "/signUp", "/confirm/**")
                .permitAll()
                .antMatchers("/admin/**")
                .hasRole("ADMIN")
                .antMatchers("/ws", "/ws/**", "/sessions/search", "/films/*/chat", "/films/*/chat/messages",
                        "/images/**", "/profile")
                .authenticated()
                .anyRequest().authenticated()
            .and()
                .formLogin()
                    .loginPage("/signIn")
                    .loginProcessingUrl("/signIn")
                    .usernameParameter("username")
                    .passwordParameter("password")
                    .failureUrl("/signIn?error")
                    .successHandler(roleAwareAuthenticationSuccessHandler)
                    .permitAll()
            .and()
                .rememberMe()
                    .rememberMeParameter("remember-me")
                    .tokenRepository(persistentTokenRepository)
                    .userDetailsService(userDetailsService)
                    .key(rememberMeKey)
                    .tokenValiditySeconds(rememberMeSeconds)
            .and()
                .logout()
                    .logoutUrl("/logout")
                    .logoutSuccessUrl("/signIn?logout")
                    .invalidateHttpSession(true)
                    .deleteCookies("JSESSIONID", "remember-me")
                    .permitAll()
            .and()
                .headers()
                    .contentSecurityPolicy("default-src 'self'; img-src 'self' data:; style-src 'self'; "
                            + "script-src 'self'; connect-src 'self' ws: wss:; object-src 'none'; "
                            + "base-uri 'self'; frame-ancestors 'none'; form-action 'self'")
                .and()
                    .frameOptions().deny();
        return http.build();
    }
}
