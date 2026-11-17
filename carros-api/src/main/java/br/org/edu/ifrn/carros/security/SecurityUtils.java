package br.org.edu.ifrn.carros.security;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Identidade do usuario autenticado, sempre extraida do JWT validado. */
public final class SecurityUtils {
    public static final String ANONIMO = "anonimo";
    private SecurityUtils() {}

    private static Jwt jwtAtual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? jwt : null;
    }

    /** E-mail do usuario autenticado (para auditoria) ou "anonimo". */
    public static String emailAtual() {
        Jwt jwt = jwtAtual();
        return jwt == null ? ANONIMO : jwt.getClaimAsString("email");
    }

    public static boolean isAdmin() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream().anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
    }

    public static boolean temPerfil(String perfil) {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getAuthorities().stream()
                .anyMatch(a -> ("ROLE_" + perfil).equals(a.getAuthority()));
    }

    public static boolean isFuncionario() {
        return isAdmin() || temPerfil("GERENTE") || temPerfil("VENDEDOR");
    }

    /** ID do usuario autenticado ou null. */
    public static Long idAtual() {
        Jwt jwt = jwtAtual();
        return jwt == null ? null : Long.valueOf(jwt.getSubject());
    }
}
