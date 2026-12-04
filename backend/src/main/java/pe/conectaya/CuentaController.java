package pe.conectaya;

import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.nio.charset.StandardCharsets;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.beans.factory.annotation.Value;
import java.util.LinkedHashMap;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class CuentaController {
    private final Consultas db;
    private final Sesiones sesiones;
    private final String frontend;
    private final boolean recuperacionDemo;
    private final BCryptPasswordEncoder bcrypt = new BCryptPasswordEncoder();

    CuentaController(Consultas db, Sesiones sesiones, @Value("${app.frontend}") String frontend, @Value("${app.recuperacion-demo}") boolean recuperacionDemo) {
        this.db = db;
        this.sesiones = sesiones;
        this.frontend = frontend;
        this.recuperacionDemo = recuperacionDemo;
    }

    @PostMapping("/auth/registrar")
    public Object registrar(@RequestBody Map<String, Object> b) {
        exigir(b, "nombre", "apellido", "correo", "password", "rol");
        String nombre = nombre(b.get("nombre"));
        String apellido = nombre(b.get("apellido"));
        String correo = correo(b.get("correo"));
        String telefono = telefono(b.get("telefono"));
        String rol = txt(b.get("rol"));
        if (!List.of("cliente", "profesional").contains(rol)) throw new Fallo(400, "Tipo de usuario inválido");

        var usuario = db.usuarioRegistrar(nombre, apellido, correo, telefono, dni(b.get("dni")), bcrypt.encode(password(b.get("password"))), rol);
        return creado(Map.of("usuario", usuario, "token", sesiones.firmar(usuario)));
    }

    @PostMapping("/auth/iniciar-sesion")
    public Object iniciarSesion(@RequestBody Map<String, Object> b) {
        exigir(b, "correo", "password");
        var u = db.usuarioPorCorreo(txt(b.get("correo")).toLowerCase(Locale.ROOT));
        if (u == null || !(b.get("password") instanceof String clave) || !bcrypt.matches(clave, u.get("password_hash").toString())) {
            throw new Fallo(401, "Correo o contraseña incorrectos");
        }
        Sesiones.revisarEstado(u);
        var usuario = new LinkedHashMap<>(u);
        usuario.remove("password_hash");
        usuario.remove("estado");
        return Map.of("usuario", usuario, "token", sesiones.firmar(usuario));
    }

    @PostMapping("/auth/recuperar-password")
    public Object recuperarPassword(@RequestBody Map<String, Object> b) {
        exigir(b, "correo");
        String mensaje = "Si el correo está registrado, recibirás las instrucciones cuando el envío por correo esté habilitado.";
        var u = db.usuarioPorCorreo(txt(b.get("correo")).toLowerCase(Locale.ROOT));
        if (!recuperacionDemo || u == null || !"activo".equals(u.get("estado"))) return Map.of("mensaje", mensaje);
        String token = db.recuperacionPasswordCrear(u.get("id"));
        return Map.of("mensaje", "Enlace de recuperación para la demostración local.",
            "enlace_dev", frontend + "/#/restablecer?token=" + token);
    }

    @PostMapping("/auth/restablecer-password")
    public Object restablecerPassword(@RequestBody Map<String, Object> b) {
        exigir(b, "token", "password");
        String token = txt(b.get("token"));
        if (!token.matches("(?i)[a-f0-9]{8}(-[a-f0-9]{4}){3}-[a-f0-9]{12}") ||
            !db.recuperacionPasswordConsumir(token, bcrypt.encode(password(b.get("password"))))) {
            throw new Fallo(400, "El enlace no es válido o ya venció");
        }
        return Map.of("mensaje", "Contraseña actualizada. Ya puedes iniciar sesión.");
    }

    @GetMapping("/usuarios/perfil")
    @Acceso
    public Object verPerfil(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.usuarioPorId(u.id());
    }

    @PutMapping("/usuarios/perfil")
    @Acceso
    public Object editarPerfil(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        var cambios = new LinkedHashMap<String, Object>();
        for (String campo : List.of("nombre", "apellido")) {
            if (b.containsKey(campo)) cambios.put(campo, nombre(b.get(campo)));
        }
        cambios.putAll(datosIdentidad(b));
        return db.usuarioEditar(u.id(), cambios);
    }

    @PutMapping("/usuarios/password")
    @Acceso
    public Object cambiarPassword(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        exigir(b, "actual", "nueva");
        String nueva = password(b.get("nueva"));
        var actual = db.one("SELECT password_hash FROM usuarios WHERE id_usuario=$1", u.id());
        if (!(b.get("actual") instanceof String clave) || !bcrypt.matches(clave, actual.get("password_hash").toString())) {
            throw new Fallo(400, "La contraseña actual no es correcta");
        }
        db.usuarioCambiarPassword(u.id(), bcrypt.encode(nueva));
        return Map.of("mensaje", "Contraseña actualizada");
    }

    private static String nombre(Object v) {
        String nombre = txt(v);
        if (nombre.length() < 2 || nombre.length() > 100) throw new Fallo(400, "Usa de 2 a 100 caracteres para el nombre y apellido");
        return nombre;
    }

    static Map<String, Object> datosIdentidad(Map<String, Object> b) {
        var datos = new LinkedHashMap<String, Object>();
        if (b.containsKey("correo")) datos.put("correo", correo(b.get("correo")));
        if (b.containsKey("telefono")) datos.put("telefono", telefono(b.get("telefono")));
        if (b.containsKey("dni") && !txt(b.get("dni")).isEmpty()) datos.put("dni", dni(b.get("dni")));
        return datos;
    }

    private static String dni(Object v) {
        String dni = txt(v);
        if (!dni.matches("[0-9]{8}")) throw new Fallo(400, "El DNI debe contener 8 dígitos");
        return dni;
    }

    private static String telefono(Object v) {
        String telefono = txt(v);
        if (!telefono.matches("[0-9]{9}")) throw new Fallo(400, "El teléfono debe contener exactamente 9 dígitos");
        return telefono;
    }

    private static String correo(Object v) {
        String correo = txt(v).toLowerCase(Locale.ROOT);
        if (correo.length() > 150 || !correo.matches("[a-z0-9._%+-]+@[a-z0-9.-]+\\.[a-z]{2,}")) {
            throw new Fallo(400, "El correo no tiene un formato válido");
        }
        return correo;
    }

    private static String password(Object v) {
        if (!(v instanceof String clave) || clave.length() < 6 || clave.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new Fallo(400, "La contraseña debe tener al menos 6 caracteres y un máximo de 72 bytes");
        }
        return clave;
    }
}
