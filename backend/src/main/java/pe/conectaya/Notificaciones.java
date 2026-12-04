package pe.conectaya;

import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

@Service
class Notificaciones {
    private final Consultas db;

    Notificaciones(Consultas db) {
        this.db = db;
    }

    void generar(Object usuario, String texto) {
        try {
            db.notificacionCrear(usuario, texto);
        } catch (DataAccessException e) {
            LoggerFactory.getLogger(Notificaciones.class).warn("No se pudo crear la notificación", e);
        }
    }
}
