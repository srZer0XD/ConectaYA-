package pe.conectaya;

import com.nimbusds.jose.JOSEException;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jose.crypto.MACVerifier;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.ParseException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.Date;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
class Sesiones implements HandlerInterceptor {
    record Usuario(long id, String rol, Long proId) {}

    private final Consultas db;
    private final byte[] clave;

    Sesiones(Consultas db, @Value("${app.jwt-secret}") String secreto) throws NoSuchAlgorithmException {
        this.db = db;
        if (secreto.length() < 32) throw new IllegalArgumentException("JWT_SECRET debe tener al menos 32 caracteres");
        clave = MessageDigest.getInstance("SHA-256").digest(secreto.getBytes(StandardCharsets.UTF_8));
    }

    String firmar(Map<String, Object> usuario) {
        var ahora = Instant.now();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), new JWTClaimsSet.Builder()
            .claim("id", usuario.get("id")).claim("rol", usuario.get("rol"))
            .issueTime(Date.from(ahora)).expirationTime(Date.from(ahora.plus(8, ChronoUnit.HOURS))).build());
        try {
            jwt.sign(new MACSigner(clave));
            return jwt.serialize();
        } catch (JOSEException e) {
            throw new IllegalStateException("No se pudo firmar la sesión", e);
        }
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        if (!(handler instanceof HandlerMethod metodo)) return true;
        var acceso = metodo.getMethodAnnotation(Acceso.class);
        if (acceso == null) return true;
        var cuenta = db.usuarioPorId(idVerificado(req.getHeader("Authorization")));
        if (cuenta == null) throw new Fallo(401, "Sesión inválida o expirada");
        revisarEstado(cuenta);
        String rol = cuenta.get("rol").toString();
        if (acceso.value().length > 0 && !Arrays.asList(acceso.value()).contains(rol)) {
            throw new Fallo(403, "No tienes permiso para esta acción");
        }
        long uid = ((Number) cuenta.get("id")).longValue();
        Long proId = null;
        if ("profesional".equals(rol)) {
            Object ficha = cuenta.get("profesional_id");
            proId = ((Number) (ficha == null ? db.profesionalAsegurar(uid) : ficha)).longValue();
        }
        req.setAttribute("cuenta", new Usuario(uid, rol, proId));
        return true;
    }

    static void revisarEstado(Map<String, Object> cuenta) {
        if ("activo".equals(cuenta.get("estado"))) return;
        String estado = "bloqueado".equals(cuenta.get("estado")) ? "bloqueada" : "inactiva";
        throw new Fallo(403, "Tu cuenta está " + estado + ". Contacta a soporte.");
    }

    private long idVerificado(String autorizacion) {
        if (autorizacion != null && autorizacion.startsWith("Bearer ")) {
            try {
                var jwt = SignedJWT.parse(autorizacion.substring(7));
                if (JWSAlgorithm.HS256.equals(jwt.getHeader().getAlgorithm()) && jwt.verify(new MACVerifier(clave))) {
                    var datos = jwt.getJWTClaimsSet();
                    if (datos.getExpirationTime() != null && datos.getExpirationTime().toInstant().isAfter(Instant.now())) {
                        return datos.getLongClaim("id");
                    }
                }
            } catch (ParseException | JOSEException | NullPointerException ignored) {
                // Se devuelve la misma respuesta para cualquier sesión inválida.
            }
        }
        throw new Fallo(401, "Sesión inválida o expirada");
    }
}
