package pe.conectaya;

import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.format.DateTimeFormatter;
import org.springframework.web.bind.annotation.*;
import static pe.conectaya.Datos.*;

@RestController
@RequestMapping("/api")
class ReservaController {
    private final Consultas db;
    private final Notificaciones notificaciones;

    ReservaController(Consultas db, Notificaciones notificaciones) {
        this.db = db;
        this.notificaciones = notificaciones;
    }

    @PostMapping("/reservas")
    @Acceso("cliente")
    public Object crear(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        exigir(b, "servicio_id", "fecha", "hora");
        String fecha = txt(b.get("fecha"));
        String hora = hora(b.get("hora"));
        try {
            if (!fecha.matches("\\d{4}-\\d{2}-\\d{2}")) throw new Fallo(400, "Elige una fecha válida");
            LocalDate.parse(fecha);
        } catch (DateTimeParseException e) {
            throw new Fallo(400, "Elige una fecha válida");
        }
        var servicio = encontrado(db.servicioPorId(id(b.get("servicio_id"))), "El servicio no está disponible");
        if (coincide(servicio.get("profesional_usuario_id"), u.id())) throw new Fallo(400, "No puedes reservar tu propio servicio");
        if (db.reservaYaPaso(fecha, hora)) throw new Fallo(400, "La fecha y la hora deben ser posteriores a este momento");
        Object profesional = servicio.get("profesional_id");
        Object duracion = servicio.get("duracion");
        var inicio = java.time.LocalTime.parse(hora);
        int minutos = inicio.getHour() * 60 + inicio.getMinute();
        if (minutos + ((Number) duracion).intValue() > 1440) {
            throw new Fallo(400, "La reserva debe terminar como máximo a medianoche del mismo día");
        }
        var horario = db.reservaAgenda(profesional, fecha, hora, duracion);
        if (!Boolean.TRUE.equals(horario.get("tiene"))) {
            throw new Fallo(409, "El profesional todavía no ha configurado su disponibilidad");
        }
        if (!Boolean.TRUE.equals(horario.get("cabe"))) {
            throw new Fallo(409, "El servicio (" + duracion + " min) debe caber en el horario del profesional.");
        }
        if (db.reservaConflicto(profesional, fecha, hora, duracion) != null) {
            throw new Fallo(409, "Ese horario ya está reservado. Elige otro.");
        }
        var datos = new LinkedHashMap<String, Object>();
        String mensaje = limitar(b.get("mensaje"), 500);
        datos.put("mensaje", mensaje.isEmpty() ? null : mensaje);
        datos.putAll(Map.of("cliente_id", u.id(), "profesional_id", profesional, "servicio_id", servicio.get("id"),
            "fecha", fecha, "hora", hora, "duracion", duracion));
        var reserva = db.reservaCrear(datos);
        notificaciones.generar(servicio.get("profesional_usuario_id"),
            "Nueva solicitud de reserva para \"" + servicio.get("nombre") + "\" el " + fechaPeru(fecha) + " a las " + hora + ".");
        return creado(db.reservaPorId(reserva.get("id")));
    }

    @GetMapping("/reservas/mias")
    @Acceso("cliente")
    public Object misReservas(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.reservaPorCliente(u.id());
    }

    @GetMapping("/reservas/solicitudes")
    @Acceso("profesional")
    public Object solicitudesRecibidas(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.reservaSolicitudes(u.proId());
    }

    @GetMapping("/reservas/agenda")
    @Acceso("profesional")
    public Object agenda(@RequestAttribute("cuenta") Sesiones.Usuario u) {
        return db.reservaConfirmadas(u.proId());
    }

    @GetMapping("/reservas/{id}/estado")
    @Acceso
    public Object consultarEstado(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) {
        var r = participante(id, u);
        return Map.of("id", r.get("id"), "estado", r.get("estado"));
    }

    @GetMapping("/reservas/{id}")
    @Acceso
    public Object detalle(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) {
        return participante(id, u);
    }

    @PutMapping("/reservas/{id}/responder")
    @Acceso("profesional")
    public Object responder(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id, @RequestBody Map<String, Object> b) {
        exigir(b, "aceptar");
        var r = propietario(id, u, true);
        if (!List.of("true", "false").contains(txt(b.get("aceptar")))) throw new Fallo(400, "Respuesta de reserva inválida");
        boolean aceptar = Boolean.parseBoolean(txt(b.get("aceptar")));
        if (db.reservaResponder(id, aceptar) == null) throw new Fallo(409, "Esta solicitud ya fue respondida");
        notificaciones.generar(r.get("cliente_id"), "Tu reserva de \"" + r.get("servicio") + "\" fue "
            + (aceptar ? "aceptada." : "rechazada."));
        return db.reservaPorId(id);
    }

    @PutMapping("/reservas/{id}/cancelar")
    @Acceso("cliente")
    public Object cancelar(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id, @RequestBody(required = false) Map<String, Object> b) {
        var r = propietario(id, u, false);
        String motivo = limitar(b == null ? null : b.get("motivo"), 300);
        if (db.reservaCancelar(id, motivo.isEmpty() ? null : motivo) == null) throw new Fallo(409, "Esta reserva ya no se puede cancelar");
        notificaciones.generar(r.get("profesional_usuario_id"),
            "Se canceló la reserva de \"" + r.get("servicio") + "\" del " + fechaPeru(r.get("fecha").toString()) + "."
                + (motivo.isEmpty() ? "" : " Motivo: " + motivo));
        return db.reservaPorId(id);
    }

    @PutMapping("/reservas/{id}/finalizar")
    @Acceso("profesional")
    public Object finalizar(@RequestAttribute("cuenta") Sesiones.Usuario u, @PathVariable("id") long id) {
        var r = propietario(id, u, true);
        if (db.reservaCompletar(id) == null) throw new Fallo(409, "Solo puedes finalizar reservas aceptadas");
        notificaciones.generar(r.get("cliente_id"), "Tu servicio \"" + r.get("servicio") + "\" finalizó. ¿Quieres calificarlo?");
        return db.reservaPorId(id);
    }

    @PostMapping("/calificaciones")
    @Acceso("cliente")
    public Object calificar(@RequestAttribute("cuenta") Sesiones.Usuario u, @RequestBody Map<String, Object> b) {
        exigir(b, "reserva_id", "puntaje");
        int puntaje = (int) entero(b.get("puntaje"), 1, 5, "El puntaje debe ser de 1 a 5");
        long reserva = id(b.get("reserva_id"));
        var r = propietario(reserva, u, false);
        if (!"completada".equals(r.get("estado"))) throw new Fallo(409, "Solo puedes calificar servicios finalizados");
        if (db.calificacionDeReserva(reserva) != null) throw new Fallo(409, "Ya calificaste este servicio");
        String comentario = limitar(b.get("comentario"), 1000);
        var calificacion = db.calificacionCrear(r, puntaje, comentario.isEmpty() ? null : comentario);
        notificaciones.generar(r.get("profesional_usuario_id"),
            "Recibiste una calificación de " + puntaje + " por \"" + r.get("servicio") + "\".");
        return creado(calificacion);
    }

    @GetMapping("/calificaciones/profesional/{id}")
    public Object listarCalificaciones(@PathVariable("id") long id) {
        return db.calificacionPorProfesional(id);
    }

    private Map<String, Object> participante(long id, Sesiones.Usuario u) {
        var r = db.reservaPorId(id);
        if (r == null || !(coincide(r.get("cliente_id"), u.id()) || coincide(r.get("profesional_id"), u.proId()))) {
            throw new Fallo(404, "Reserva no encontrada");
        }
        return r;
    }

    private Map<String, Object> propietario(long id, Sesiones.Usuario u, boolean profesional) {
        var r = db.reservaPorId(id);
        if (r == null || !(profesional ? coincide(r.get("profesional_id"), u.proId()) : coincide(r.get("cliente_id"), u.id()))) {
            throw new Fallo(404, "Reserva no encontrada");
        }
        return r;
    }

    private String fechaPeru(String fecha) {
        return LocalDate.parse(fecha).format(DateTimeFormatter.ofPattern("dd/MM/uuuu"));
    }
}
