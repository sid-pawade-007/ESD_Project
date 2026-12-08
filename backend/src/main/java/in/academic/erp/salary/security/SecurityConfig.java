package in.academic.erp.salary.security;

import in.academic.erp.salary.dto.ApiError;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.config.oauth2.client.CommonOAuth2Provider;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;
import org.springframework.security.web.csrf.CsrfException;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.web.cors.CorsConfiguration;
import tools.jackson.databind.ObjectMapper;

@Configuration(proxyBeanMethods = false)
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            GoogleOidcUserService googleUsers,
            ObjectMapper json,
            @Value("${erp.oauth.google.client-id}") String clientId,
            @Value("${erp.oauth.google.client-secret}") String clientSecret,
            @Value("${erp.oauth.google.redirect-uri}") String redirectUri) throws Exception {
        var logoutPost = PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, "/api/auth/logout");
        http
                .authorizeHttpRequests(requests -> requests
                        .requestMatchers(HttpMethod.GET, "/oauth2/authorization/google", "/login/oauth2/code/google",
                                "/login").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/auth/me").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/auth/logout").hasAnyRole("USER", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/employee", "/api/employee/**").hasRole("USER")
                        .requestMatchers(HttpMethod.GET, "/admin", "/api/admin/**").hasRole("ADMIN")
                        .anyRequest().denyAll())
                .cors(cors -> cors.configurationSource(request -> new CorsConfiguration()))
                .csrf(Customizer.withDefaults())
                .sessionManagement(sessions -> sessions
                        .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
                        .sessionFixation(fixation -> fixation.changeSessionId()))
                .requestCache(AbstractHttpConfigurer::disable)
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((request, response, failure) ->
                                writeError(json, request, response, HttpStatus.UNAUTHORIZED, "Sign in to continue."))
                        .accessDeniedHandler((request, response, failure) -> {
                            if (signedIn()) {
                                var message = failure instanceof CsrfException ? "Invalid CSRF token." : "Access denied.";
                                writeError(json, request, response, HttpStatus.FORBIDDEN, message);
                            } else {
                                writeError(json, request, response, HttpStatus.UNAUTHORIZED, "Sign in to continue.");
                            }
                        }))
                .logout(logout -> logout
                        .logoutRequestMatcher(request -> logoutPost.matches(request) && signedIn())
                        .deleteCookies("JSESSIONID")
                        .logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)));

        if (!clientId.isBlank() && !clientSecret.isBlank()) {
            configureGoogle(http, googleUsers, clientId, clientSecret, redirectUri);
        }
        return http.build();
    }

    private void configureGoogle(HttpSecurity http, GoogleOidcUserService googleUsers,
            String clientId, String clientSecret, String redirectUri) throws Exception {
        var google = CommonOAuth2Provider.GOOGLE.getBuilder("google")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .scope("openid", "email")
                .tokenUri("https://oauth2.googleapis.com/token")
                .redirectUri(redirectUri)
                .build();
        var registrations = new InMemoryClientRegistrationRepository(google);
        var resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations, "/oauth2/authorization");
        var pkce = OAuth2AuthorizationRequestCustomizers.withPkce();
        resolver.setAuthorizationRequestCustomizer(builder -> {
            pkce.accept(builder);
            builder.additionalParameters(parameters -> parameters.put("prompt", "select_account"));
        });

        http.oauth2Login(oauth -> oauth
                .clientRegistrationRepository(registrations)
                .authorizedClientRepository(new HttpSessionOAuth2AuthorizedClientRepository())
                .loginPage("/login")
                .authorizationEndpoint(endpoint -> endpoint.authorizationRequestResolver(resolver))
                .userInfoEndpoint(info -> info.oidcUserService(googleUsers))
                .successHandler((request, response, authentication) -> {
                    var account = (ErpPrincipal) authentication.getPrincipal();
                    var destination = account.role() == ErpRole.ADMIN ? "/admin" : "/employee";
                    response.sendRedirect(request.getContextPath() + destination);
                })
                .failureHandler((request, response, failure) ->
                        response.sendRedirect(request.getContextPath() + "/login?error")));
    }

    private static boolean signedIn() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        return authentication != null && authentication.isAuthenticated()
                && authentication.getPrincipal() instanceof ErpPrincipal;
    }

    private static void writeError(ObjectMapper json, HttpServletRequest request, HttpServletResponse response,
            HttpStatus status, String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        json.writeValue(response.getOutputStream(), ApiError.of(status, message, request.getRequestURI()));
    }
}
