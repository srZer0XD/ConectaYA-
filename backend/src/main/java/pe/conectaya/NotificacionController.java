package pe.conectaya;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class NotificacionController {
    private final Consultas db;

    NotificacionController(Consultas db) {
        this.db = db;
    }

    @GetMapping("/notificaciones")
    @Acceso
    public Object listar(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.notificacionListar(u.id());
    }

    @PutMapping("/notificaciones/leidas")
    @Acceso
    public Object marcarTodas(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        db.notificacionMarcarTodas(u.id());
        return Map.of("ok", true);
    }

    @PutMapping("/notificaciones/{id}/leida")
    @Acceso
    public Object marcarComoLeida(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) {
        return encontrado(db.notificacionMarcar(id, u.id()), "Notificación no encontrada");
    }
}
