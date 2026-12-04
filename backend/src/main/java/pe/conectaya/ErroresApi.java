package pe.conectaya;

import java.sql.SQLException;
import java.util.Map;
import org.postgresql.util.PSQLException;
import org.springframework.dao.DataAccessException;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.ServletRequestBindingException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
class ErroresApi {
    @ExceptionHandler(Fallo.class)
    ResponseEntity<Map<String, String>> fallo(Fallo fallo) {
        return respuesta(fallo.codigo, fallo.getMessage());
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, ServletRequestBindingException.class,
        MethodArgumentTypeMismatchException.class})
    ResponseEntity<Map<String, String>> formato() {
        return respuesta(400, "Datos con formato inválido o incompletos");
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    ResponseEntity<Map<String, String>> tamano() {
        return respuesta(400, "La carga supera el tamaño permitido");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, String>> inexistente() {
        return respuesta(404, "Ruta no encontrada");
    }

    @ExceptionHandler(DataAccessException.class)
    ResponseEntity<Map<String, String>> base(DataAccessException error) {
        if (error.getMostSpecificCause() instanceof SQLException sql && sql.getSQLState() != null) {
            return switch (sql.getSQLState()) {
                case "23505" -> respuesta(409, duplicado(sql));
                case "23P01" -> respuesta(409, "Ese horario ya está reservado. Elige otro.");
                case "23514", "23503", "23502", "22001", "22P02", "22007", "22008", "22003" ->
                    respuesta(400, "Algún dato no cumple las reglas de la base de datos");
                case "P0001" -> respuesta(400, sql instanceof PSQLException pg && pg.getServerErrorMessage() != null
                    ? pg.getServerErrorMessage().getMessage() : "La operación no cumple las reglas de la base de datos");
                default -> interno(error);
            };
        }
        return interno(error);
    }

    private String duplicado(SQLException sql) {
        String restriccion = sql instanceof PSQLException pg && pg.getServerErrorMessage() != null
            ? pg.getServerErrorMessage().getConstraint() : null;
        if (restriccion == null) return "Ya existe un registro con esos datos";
        return switch (restriccion) {
            case "usuarios_dni_unico" -> "El DNI ya está registrado en otra cuenta";
            case "usuarios_telefono_unico" -> "El teléfono ya está registrado en otra cuenta";
            case "usuarios_correo_unico", "usuarios_email_key" -> "Ya existe una cuenta con ese correo";
            case "uq_servicio_profesional_nombre" -> "Ya tienes un servicio con ese nombre";
            case "categorias_servicio_nombre_key" -> "Ya existe una categoría con ese nombre";
            case "calificaciones_id_reserva_key" -> "Ya calificaste este servicio";
            case "uq_disponibilidad" -> "Hay horarios repetidos";
            default -> "Ya existe un registro con esos datos";
        };
    }

    private ResponseEntity<Map<String, String>> interno(Exception e) {
        org.slf4j.LoggerFactory.getLogger(ErroresApi.class).error("Error en el backend", e);
        return respuesta(500, "Error interno del servidor");
    }

    private ResponseEntity<Map<String, String>> respuesta(int codigo, String mensaje) {
        return ResponseEntity.status(codigo).body(Map.of("error", mensaje));
    }
}
