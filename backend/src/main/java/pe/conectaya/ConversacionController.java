package pe.conectaya;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class ConversacionController {
    private final Consultas db;

    ConversacionController(Consultas db) {
        this.db = db;
    }

    @GetMapping("/conversaciones")
    @Acceso({"cliente", "profesional"})
    public Object listar(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.conversacionListar(u.id());
    }

    @GetMapping("/conversaciones/sin-leer")
    @Acceso({"cliente", "profesional"})
    public Object sinLeer(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return Map.of("total", db.conversacionSinLeer(u.id()));
    }

    @PostMapping("/conversaciones")
    @Acceso("cliente")
    public Object iniciar(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        exigir(b, "profesional_id");
        long profesional = id(b.get("profesional_id"));
        Long servicio = txt(b.get("servicio_id")).isEmpty() ? null : id(b.get("servicio_id"));
        var p = encontrado(db.conversacionProfesionalActivo(profesional), "El profesional no está disponible");
        if (coincide(p.get("usuario_id"), u.id())) throw new Fallo(400, "No puedes escribirte a ti mismo");
        if (servicio != null && db.conversacionServicioDe(servicio, profesional) == null) {
            throw new Fallo(400, "Ese servicio no pertenece al profesional");
        }
        return creado(db.conversacionIniciar(u.id(), profesional, servicio));
    }

    @GetMapping("/conversaciones/{id}/mensajes")
    @Acceso({"cliente", "profesional"})
    public Object mensajes(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) {
        var conversacion = participante(id, u);
        return Map.of("conversacion", conversacion, "mensajes", db.mensajeListar(id, u.id()));
    }

    @PostMapping("/conversaciones/{id}/mensajes")
    @Acceso({"cliente", "profesional"})
    public Object enviar(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id, @RequestBody Map<String, Object> b) {
        exigir(b, "contenido");
        var conversacion = participante(id, u);
        if (!"activa".equals(conversacion.get("estado"))) throw new Fallo(409, "Esta conversación está cerrada");
        String contenido = txt(b.get("contenido"));
        if (contenido.length() > 2000) throw new Fallo(400, "El mensaje no puede superar los 2000 caracteres");
        return creado(db.mensajeEnviar(id, u.id(), contenido));
    }

    private Map<String, Object> participante(long id, Sesiones.Usuario u) {
        var c = db.conversacionPorId(id);
        if (c == null || !(coincide(c.get("cliente_id"), u.id()) || coincide(c.get("profesional_usuario_id"), u.id()))) {
            throw new Fallo(404, "Conversación no encontrada");
        }
        return c;
    }
}
