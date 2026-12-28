package cm.ensp.factures.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import java.io.IOException;

/** Toute page interne exige une session du personnel. L'espace client gère sa propre session. */
@Configuration
public class Securite implements WebMvcConfigurer {
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) throws IOException {
                if (req.getSession().getAttribute("utilisateur") != null) return true;
                res.sendRedirect(req.getContextPath() + "/connexion");
                return false;
            }
        }).excludePathPatterns("/", "/connexion", "/client/**", "/style.css", "/error");
    }
}
