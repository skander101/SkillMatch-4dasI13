package tn.esprit.skillmatch.alertes.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import tn.esprit.skillmatch.alertes.security.AdminInterceptor;
import tn.esprit.skillmatch.alertes.security.CandidatInterceptor;
import tn.esprit.skillmatch.alertes.security.NotificationInterceptor;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    private static final String[] ADMIN_PATHS = {
            "/api/alerts/admin", "/api/alerts/admin/**",
            "/api/favorites/admin", "/api/favorites/admin/**"
    };

    private final CandidatInterceptor candidatInterceptor;
    private final AdminInterceptor adminInterceptor;
    private final NotificationInterceptor notificationInterceptor;

    public WebConfig(CandidatInterceptor candidatInterceptor, AdminInterceptor adminInterceptor,
                     NotificationInterceptor notificationInterceptor) {
        this.candidatInterceptor = candidatInterceptor;
        this.adminInterceptor = adminInterceptor;
        this.notificationInterceptor = notificationInterceptor;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        // Back office : rôle ADMIN
        registry.addInterceptor(adminInterceptor)
                .addPathPatterns(ADMIN_PATHS)
                .addPathPatterns("/api/admin/events", "/api/admin/events/**");
        registry.addInterceptor(notificationInterceptor)
                .addPathPatterns("/api/notifications", "/api/notifications/**");
        // Front office : rôle CANDIDAT
        registry.addInterceptor(candidatInterceptor)
                .addPathPatterns("/api/alerts/**", "/api/favorites/**")
                .excludePathPatterns(ADMIN_PATHS);
    }
}
