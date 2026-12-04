package pe.conectaya;

import java.util.List;
import java.util.ArrayList;
import java.math.BigDecimal;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class Consultas extends BaseDatos {
    Consultas(JdbcTemplate jdbc) {
        super(jdbc);
    }

    Map<String, Object> usuarioPorCorreo(Object correo) {
        return one("""
            SELECT id_usuario AS id, nombre, apellido, email AS correo, password_hash, rol, estado, (SELECT id FROM fotos_usuario WHERE usuario=usuarios.id_usuario) AS foto_id FROM usuarios WHERE lower(email)=$1
            """, correo);
    }

    Map<String, Object> usuarioPorId(Object id) {
        return one("""
            SELECT u.id_usuario AS id, u.nombre, u.apellido, u.email AS correo, u.telefono, u.dni, u.rol, u.estado, p.id_profesional AS profesional_id,
            (SELECT id FROM fotos_usuario WHERE usuario=u.id_usuario) AS foto_id
            FROM usuarios u LEFT JOIN profesionales p ON p.id_usuario=u.id_usuario WHERE u.id_usuario=$1
            """, id);
    }

    List<Map<String, Object>> usuarioListar() {
        return rows("""
            SELECT id_usuario AS id, nombre, apellido, email AS correo, rol, estado FROM usuarios ORDER BY id_usuario
            """);
    }

    Map<String, Object> usuarioCambiarEstado(Object id, Object estado) {
        return one("""
            UPDATE usuarios SET estado=$2 WHERE id_usuario=$1 RETURNING id_usuario AS id, estado
            """, id, estado);
    }

    void usuarioCambiarPassword(Object id, Object hash) {
        write("""
            UPDATE usuarios SET password_hash=$2 WHERE id_usuario=$1
            """, id, hash);
    }

    Map<String, Object> recuperacionPasswordVigente(Object token) {
        return one("""
            SELECT id_recuperacion AS id, id_usuario AS usuario_id FROM recuperacion_password WHERE token=$1::uuid AND NOT usado AND fecha_expiracion > CURRENT_TIMESTAMP
            """, token);
    }

    Map<String, Object> profesionalPublico(Object id) {
        return one("""
            SELECT
            p.id_profesional AS id, p.id_usuario AS usuario_id, u.nombre, u.apellido, p.titulo, p.descripcion,
            (SELECT id FROM fotos_usuario WHERE usuario=u.id_usuario) AS foto_id,
            (p.estado='activo') AS verificado, p.estado, p.experiencia_anios AS anios_experiencia,
            ub.distrito, ub.provincia, ub.departamento, ub.provincia AS ciudad,
            ROUND(p.calificacion_promedio,1) AS promedio, p.cantidad_calificaciones AS resenas FROM profesionales p JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE p.id_profesional=$1 AND p.estado<>'inactivo' AND u.estado='activo'
            """, id);
    }

    Map<String, Object> profesionalPropio(Object id) {
        return one("""
            SELECT
            p.id_profesional AS id, p.id_usuario AS usuario_id, u.nombre, u.apellido, p.titulo, p.descripcion,
            (SELECT id FROM fotos_usuario WHERE usuario=u.id_usuario) AS foto_id,
            (p.estado='activo') AS verificado, p.estado, p.experiencia_anios AS anios_experiencia,
            ub.distrito, ub.provincia, ub.departamento, ub.provincia AS ciudad,
            ROUND(p.calificacion_promedio,1) AS promedio, p.cantidad_calificaciones AS resenas, p.fecha_inicio_profesion, ub.direccion, u.email AS correo, u.telefono, u.dni,
            (SELECT c.valor FROM contactos_profesional c WHERE c.id_profesional=p.id_profesional AND c.tipo_contacto='email' ORDER BY c.es_principal DESC, c.id_contacto LIMIT 1) AS contacto_correo, (SELECT c.valor FROM contactos_profesional c WHERE c.id_profesional=p.id_profesional AND c.tipo_contacto='telefono' ORDER BY c.es_principal DESC, c.id_contacto LIMIT 1) AS contacto_telefono, (SELECT c.valor FROM contactos_profesional c WHERE c.id_profesional=p.id_profesional AND c.tipo_contacto='whatsapp' ORDER BY c.es_principal DESC, c.id_contacto LIMIT 1) AS contacto_whatsapp
            FROM profesionales p JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE p.id_profesional=$1
            """, id);
    }

    Map<String, Object> profesionalVerificar(Object id) {
        return one("""
            UPDATE profesionales SET estado='activo' WHERE id_profesional=$1 RETURNING id_profesional AS id, id_usuario AS usuario_id, estado
            """, id);
    }

    Map<String, Object> profesionalVerificarSiCompleto(Object id) {
        return one("""
            UPDATE profesionales SET estado='activo' WHERE id_profesional=$1 AND estado='pendiente'
            AND EXISTS (SELECT 1 FROM documentos_profesional WHERE id_profesional=$1)
            AND NOT EXISTS (SELECT 1 FROM documentos_profesional WHERE id_profesional=$1 AND estado_validacion<>'aprobado')
            RETURNING id_profesional AS id, id_usuario AS usuario_id
            """, id);
    }

    Map<String, Object> documentoProfesionalCrear(Object proId, Object tipo, Object numero, Object ruta) {
        return one("""
            INSERT INTO documentos_profesional(id_profesional,tipo_documento,numero_documento,ruta_archivo) VALUES($1,$2,$3,$4)
            ON CONFLICT (tipo_documento, numero_documento) DO UPDATE
            SET ruta_archivo=EXCLUDED.ruta_archivo, estado_validacion='pendiente', fecha_subida=CURRENT_TIMESTAMP, fecha_validacion=NULL
            WHERE documentos_profesional.id_profesional=EXCLUDED.id_profesional
            RETURNING id_documento AS id, tipo_documento AS tipo, numero_documento AS numero, estado_validacion AS estado, fecha_subida AS creado_en
            """, proId, tipo, numero, ruta);
    }

    List<Map<String, Object>> documentoProfesionalPorProfesional(Object proId) {
        return rows("""
            SELECT d.id_documento AS id, d.id_profesional AS profesional_id, d.tipo_documento AS tipo, d.numero_documento AS numero,
            d.ruta_archivo AS archivo_url, d.estado_validacion AS estado, d.fecha_subida AS creado_en, d.fecha_validacion FROM documentos_profesional d WHERE d.id_profesional=$1 ORDER BY d.fecha_subida DESC
            """, proId);
    }

    Map<String, Object> documentoProfesionalPorId(Object id) {
        return one("""
            SELECT d.id_documento AS id, d.id_profesional AS profesional_id, d.tipo_documento AS tipo, d.numero_documento AS numero,
            d.ruta_archivo AS archivo_url, d.estado_validacion AS estado, d.fecha_subida AS creado_en, d.fecha_validacion, p.id_usuario AS usuario_id FROM documentos_profesional d JOIN profesionales p ON p.id_profesional=d.id_profesional WHERE d.id_documento=$1
            """, id);
    }

    List<Map<String, Object>> documentoProfesionalTodos() {
        return rows("""
            SELECT d.id_documento AS id, d.id_profesional AS profesional_id, d.tipo_documento AS tipo, d.numero_documento AS numero,
            d.ruta_archivo AS archivo_url, d.estado_validacion AS estado, d.fecha_subida AS creado_en, d.fecha_validacion, u.nombre||' '||u.apellido AS profesional
            FROM documentos_profesional d JOIN profesionales p ON p.id_profesional=d.id_profesional JOIN usuarios u ON u.id_usuario=p.id_usuario
            ORDER BY (d.estado_validacion='pendiente') DESC, d.fecha_subida DESC
            """);
    }

    Map<String, Object> documentoProfesionalValidar(Object id, Object estado) {
        return one("""
            WITH d AS (UPDATE documentos_profesional SET estado_validacion=$2, fecha_validacion=CURRENT_TIMESTAMP WHERE id_documento=$1 RETURNING *)
            SELECT d.id_documento AS id, d.id_profesional AS profesional_id, p.id_usuario AS usuario_id, d.tipo_documento AS tipo, d.estado_validacion AS estado
            FROM d JOIN profesionales p ON p.id_profesional=d.id_profesional
            """, id, estado);
    }

    List<Map<String, Object>> categoriaServicioActivas() {
        return rows("""
            SELECT id_categoria AS id, nombre, descripcion, estado AS activa FROM categorias_servicio WHERE estado ORDER BY nombre
            """);
    }

    List<Map<String, Object>> categoriaServicioTodas() {
        return rows("""
            SELECT id_categoria AS id, nombre, descripcion, estado AS activa FROM categorias_servicio ORDER BY nombre
            """);
    }

    Map<String, Object> categoriaServicioActivaPorId(Object id) {
        return one("""
            SELECT id_categoria AS id, nombre, descripcion, estado AS activa FROM categorias_servicio WHERE id_categoria=$1 AND estado
            """, id);
    }

    Map<String, Object> categoriaServicioCrear(Object nombre, Object descripcion) {
        return one("""
            INSERT INTO categorias_servicio(nombre,descripcion) VALUES($1,$2) RETURNING id_categoria AS id, nombre, descripcion, estado AS activa
            """, nombre, descripcion);
    }

    Map<String, Object> categoriaServicioEditar(Object id, Map<String, Object> d) {
        return one("""
            UPDATE categorias_servicio SET nombre=COALESCE($2,nombre), descripcion=COALESCE($3,descripcion), estado=COALESCE($4,estado)
            WHERE id_categoria=$1 RETURNING id_categoria AS id, nombre, descripcion, estado AS activa
            """, id, d.get("nombre"), d.get("descripcion"), d.get("activa"));
    }

    Map<String, Object> servicioCrear(Object proId, Map<String, Object> d) {
        return one("""
            INSERT INTO servicios(id_profesional,id_categoria,nombre,descripcion,precio,duracion_minutos) VALUES($1,$2,$3,$4,$5,$6)
            RETURNING id_servicio AS id, nombre, precio, duracion_minutos AS duracion
            """, proId, d.get("categoria_id"), d.get("nombre"), d.get("descripcion"), d.get("precio"), d.get("duracion"));
    }

    List<Map<String, Object>> servicioPorProfesional(Object proId) {
        return rows("""
            SELECT s.id_servicio AS id, (SELECT id FROM fotos_servicio WHERE servicio=s.id_servicio AND posicion=0) AS foto_id, s.nombre, s.descripcion, s.precio, s.duracion_minutos AS duracion, (s.estado='activo') AS activo,
            c.nombre AS categoria, c.id_categoria AS categoria_id
            FROM servicios s JOIN categorias_servicio c ON c.id_categoria=s.id_categoria WHERE s.id_profesional=$1 ORDER BY s.id_servicio
            """, proId);
    }

    Map<String, Object> servicioPorId(Object id) {
        return one("""
            SELECT s.id_servicio AS id, s.id_profesional AS profesional_id, p.id_usuario AS profesional_usuario_id, s.nombre, s.precio, s.duracion_minutos AS duracion
            FROM servicios s
            JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE s.id_servicio=$1 AND s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo'
            """, id);
    }

    Map<String, Object> servicioDetalle(Object id) {
        return one("""
            SELECT s.id_servicio AS id, (SELECT id FROM fotos_servicio WHERE servicio=s.id_servicio AND posicion=0) AS foto_id, s.nombre, s.descripcion, s.precio, s.duracion_minutos AS duracion, c.nombre AS categoria,
            p.id_profesional AS profesional_id, u.nombre||' '||u.apellido AS profesional, p.titulo,
            (SELECT id FROM fotos_usuario WHERE usuario=u.id_usuario) AS profesional_foto_id, (p.estado='activo') AS verificado,
            p.experiencia_anios AS anios_experiencia, ub.provincia AS ciudad,
            ROUND(p.calificacion_promedio,1) AS calificacion, p.cantidad_calificaciones AS resenas
            FROM servicios s
            JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE s.id_servicio=$1 AND s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo'
            """, id);
    }

    List<Map<String, Object>> servicioPublicos(Object proId) {
        return rows("""
            SELECT s.id_servicio AS id, (SELECT id FROM fotos_servicio WHERE servicio=s.id_servicio AND posicion=0) AS foto_id, s.nombre, s.precio, s.duracion_minutos AS duracion, c.nombre AS categoria
            FROM servicios s
            JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE s.id_profesional=$1 AND s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo' ORDER BY s.id_servicio
            """, proId);
    }

    List<Map<String, Object>> servicioSugerencias(Object texto) {
        return rows("""
            SELECT DISTINCT s.nombre FROM servicios s
            JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo' AND s.nombre ILIKE $1 ORDER BY s.nombre LIMIT 6
            """, pattern(texto));
    }

    List<Map<String, Object>> servicioCiudades() {
        return rows("""
            SELECT DISTINCT ub.provincia AS nombre FROM servicios s
            JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional WHERE s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo' AND ub.provincia IS NOT NULL ORDER BY 1
            """);
    }

    List<Map<String, Object>> disponibilidadProfesionalPorProfesional(Object proId) {
        return rows("""
            SELECT dia_semana AS dia, to_char(hora_inicio,'HH24:MI') AS desde, CASE WHEN hora_fin=time '24:00' THEN '24:00' ELSE to_char(hora_fin,'HH24:MI') END AS hasta
            FROM disponibilidad_profesional WHERE id_profesional=$1 AND estado ORDER BY dia_semana, hora_inicio
            """, proId);
    }

    Map<String, Object> reservaAgenda(Object proId, Object fecha, Object hora, Object duracion) {
        return one("""
            SELECT EXISTS (SELECT 1 FROM disponibilidad_profesional WHERE id_profesional=$1 AND estado) AS tiene,
            EXISTS (SELECT 1 FROM disponibilidad_profesional d
            WHERE d.id_profesional=$1 AND d.estado AND d.dia_semana = EXTRACT(ISODOW FROM $2::date)::int
            AND ($2::date + d.hora_inicio) <= ($2::date + $3::time)
            AND ($2::date + $3::time + make_interval(mins => $4::int)) <= ($2::date + d.hora_fin)) AS cabe
            """, proId, fecha, hora, duracion);
    }

    Map<String, Object> reservaConflicto(Object proId, Object fecha, Object hora, Object duracion) {
        return one("""
            SELECT 1 AS x FROM reservas WHERE id_profesional=$4 AND estado IN ('pendiente','aceptada')
            AND fecha_hora_inicio < (($1::date + $2::time + make_interval(mins => $3::int)) AT TIME ZONE 'America/Lima') AND fecha_hora_fin > (($1::date + $2::time) AT TIME ZONE 'America/Lima') LIMIT 1
            """, fecha, hora, duracion, proId);
    }

    Map<String, Object> reservaCrear(Map<String, Object> d) {
        return one("""
            INSERT INTO reservas(id_cliente,id_profesional,id_servicio,fecha_hora_inicio,fecha_hora_fin,mensaje_cliente)
            VALUES($4,$5,$6,(($1::date + $2::time) AT TIME ZONE 'America/Lima'),(($1::date + $2::time + make_interval(mins => $3::int)) AT TIME ZONE 'America/Lima'),$7) RETURNING id_reserva AS id
            """, d.get("fecha"), d.get("hora"), d.get("duracion"), d.get("cliente_id"), d.get("profesional_id"), d.get("servicio_id"), d.get("mensaje"));
    }

    Map<String, Object> reservaPorId(Object id) {
        return one("""
            SELECT
            r.id_reserva AS id, r.id_cliente AS cliente_id, r.id_profesional AS profesional_id, r.id_servicio AS servicio_id,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','YYYY-MM-DD') AS fecha,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','HH24:MI') AS hora,
            to_char(r.fecha_hora_fin AT TIME ZONE 'America/Lima','HH24:MI') AS hora_fin,
            r.estado, r.mensaje_cliente, r.motivo_cancelacion, r.fecha_solicitud AS creado_en,
            s.nombre AS servicio, s.precio AS total,
            (EXTRACT(EPOCH FROM (r.fecha_hora_fin-r.fecha_hora_inicio))/60)::int AS duracion,
            p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional, uc.nombre||' '||uc.apellido AS cliente FROM reservas r
            JOIN servicios s ON s.id_servicio=r.id_servicio
            JOIN profesionales p ON p.id_profesional=r.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            JOIN usuarios uc ON uc.id_usuario=r.id_cliente WHERE r.id_reserva=$1
            """, id);
    }

    List<Map<String, Object>> reservaPorCliente(Object uid) {
        return rows("""
            SELECT
            r.id_reserva AS id, r.id_cliente AS cliente_id, r.id_profesional AS profesional_id, r.id_servicio AS servicio_id,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','YYYY-MM-DD') AS fecha,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','HH24:MI') AS hora,
            to_char(r.fecha_hora_fin AT TIME ZONE 'America/Lima','HH24:MI') AS hora_fin,
            r.estado, r.mensaje_cliente, r.motivo_cancelacion, r.fecha_solicitud AS creado_en,
            s.nombre AS servicio, s.precio AS total,
            (EXTRACT(EPOCH FROM (r.fecha_hora_fin-r.fecha_hora_inicio))/60)::int AS duracion,
            p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional, uc.nombre||' '||uc.apellido AS cliente, EXISTS(SELECT 1 FROM calificaciones ca WHERE ca.id_reserva=r.id_reserva) AS calificada
            FROM reservas r
            JOIN servicios s ON s.id_servicio=r.id_servicio
            JOIN profesionales p ON p.id_profesional=r.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            JOIN usuarios uc ON uc.id_usuario=r.id_cliente WHERE r.id_cliente=$1 ORDER BY r.fecha_hora_inicio DESC
            """, uid);
    }

    List<Map<String, Object>> reservaSolicitudes(Object proId) {
        return rows("""
            SELECT
            r.id_reserva AS id, r.id_cliente AS cliente_id, r.id_profesional AS profesional_id, r.id_servicio AS servicio_id,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','YYYY-MM-DD') AS fecha,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','HH24:MI') AS hora,
            to_char(r.fecha_hora_fin AT TIME ZONE 'America/Lima','HH24:MI') AS hora_fin,
            r.estado, r.mensaje_cliente, r.motivo_cancelacion, r.fecha_solicitud AS creado_en,
            s.nombre AS servicio, s.precio AS total,
            (EXTRACT(EPOCH FROM (r.fecha_hora_fin-r.fecha_hora_inicio))/60)::int AS duracion,
            p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional, uc.nombre||' '||uc.apellido AS cliente FROM reservas r
            JOIN servicios s ON s.id_servicio=r.id_servicio
            JOIN profesionales p ON p.id_profesional=r.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            JOIN usuarios uc ON uc.id_usuario=r.id_cliente WHERE r.id_profesional=$1 AND r.estado='pendiente' ORDER BY r.fecha_hora_inicio
            """, proId);
    }

    List<Map<String, Object>> reservaConfirmadas(Object proId) {
        return rows("""
            SELECT
            r.id_reserva AS id, r.id_cliente AS cliente_id, r.id_profesional AS profesional_id, r.id_servicio AS servicio_id,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','YYYY-MM-DD') AS fecha,
            to_char(r.fecha_hora_inicio AT TIME ZONE 'America/Lima','HH24:MI') AS hora,
            to_char(r.fecha_hora_fin AT TIME ZONE 'America/Lima','HH24:MI') AS hora_fin,
            r.estado, r.mensaje_cliente, r.motivo_cancelacion, r.fecha_solicitud AS creado_en,
            s.nombre AS servicio, s.precio AS total,
            (EXTRACT(EPOCH FROM (r.fecha_hora_fin-r.fecha_hora_inicio))/60)::int AS duracion,
            p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional, uc.nombre||' '||uc.apellido AS cliente FROM reservas r
            JOIN servicios s ON s.id_servicio=r.id_servicio
            JOIN profesionales p ON p.id_profesional=r.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            JOIN usuarios uc ON uc.id_usuario=r.id_cliente WHERE r.id_profesional=$1 AND r.estado='aceptada' ORDER BY r.fecha_hora_inicio
            """, proId);
    }

    Map<String, Object> reservaResponder(Object id, boolean aceptar) {
        return one("""
            UPDATE reservas SET estado=$2, fecha_respuesta=CURRENT_TIMESTAMP WHERE id_reserva=$1 AND estado='pendiente' RETURNING id_reserva AS id
            """, id, aceptar ? "aceptada" : "rechazada");
    }

    Map<String, Object> reservaCancelar(Object id, Object motivo) {
        return one("""
            UPDATE reservas SET estado='cancelada', fecha_cancelacion=CURRENT_TIMESTAMP, motivo_cancelacion=$2
            WHERE id_reserva=$1 AND estado IN ('pendiente','aceptada') RETURNING id_reserva AS id
            """, id, motivo);
    }

    Map<String, Object> reservaCompletar(Object id) {
        return one("""
            UPDATE reservas SET estado='completada' WHERE id_reserva=$1 AND estado='aceptada' RETURNING id_reserva AS id
            """, id);
    }

    Map<String, Object> calificacionDeReserva(Object reservaId) {
        return one("""
            SELECT id_calificacion AS id FROM calificaciones WHERE id_reserva=$1
            """, reservaId);
    }

    Map<String, Object> calificacionCrear(Map<String, Object> r, Object puntuacion, Object comentario) {
        return one("""
            INSERT INTO calificaciones(id_reserva,id_cliente,id_profesional,puntuacion,comentario) VALUES($1,$2,$3,$4,$5) RETURNING id_calificacion AS id
            """, r.get("id"), r.get("cliente_id"), r.get("profesional_id"), puntuacion, comentario);
    }

    List<Map<String, Object>> calificacionPorProfesional(Object proId) {
        return rows("""
            SELECT ca.puntuacion AS puntaje, ca.comentario, ca.fecha_calificacion AS creado_en, u.nombre||' '||u.apellido AS autor
            FROM calificaciones ca JOIN usuarios u ON u.id_usuario=ca.id_cliente
            WHERE ca.id_profesional=$1 ORDER BY ca.fecha_calificacion DESC
            """, proId);
    }

    void notificacionCrear(Object uid, Object texto) {
        write("""
            INSERT INTO notificaciones(id_usuario,texto) VALUES($1,$2)
            """, uid, texto);
    }

    List<Map<String, Object>> notificacionListar(Object uid) {
        return rows("""
            SELECT id_notificacion AS id, texto, leida, fecha_creacion AS creado_en FROM notificaciones
            WHERE id_usuario=$1 ORDER BY fecha_creacion DESC, id_notificacion DESC LIMIT 50
            """, uid);
    }

    Map<String, Object> notificacionMarcar(Object id, Object uid) {
        return one("""
            UPDATE notificaciones SET leida=TRUE WHERE id_notificacion=$1 AND id_usuario=$2 RETURNING id_notificacion AS id, leida
            """, id, uid);
    }

    void notificacionMarcarTodas(Object uid) {
        write("""
            UPDATE notificaciones SET leida=TRUE WHERE id_usuario=$1
            """, uid);
    }

    List<Map<String, Object>> conversacionListar(Object uid) {
        return rows("""
            SELECT cv.id_conversacion AS id, cv.estado, cv.id_servicio AS servicio_id, s.nombre AS servicio,
            cv.id_cliente AS cliente_id, uc.nombre||' '||uc.apellido AS cliente,
            cv.id_profesional AS profesional_id, p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional, ult.contenido AS ultimo, COALESCE(ult.fecha_envio, cv.fecha_creacion) AS actividad,
            (SELECT COUNT(*) FROM mensajes m WHERE m.id_conversacion=cv.id_conversacion AND NOT m.leido AND m.id_remitente<>$1) AS sin_leer
            FROM conversaciones cv
            JOIN usuarios uc ON uc.id_usuario=cv.id_cliente
            JOIN profesionales p ON p.id_profesional=cv.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            LEFT JOIN servicios s ON s.id_servicio=cv.id_servicio
            LEFT JOIN LATERAL (SELECT m.contenido, m.fecha_envio FROM mensajes m WHERE m.id_conversacion=cv.id_conversacion
            ORDER BY m.fecha_envio DESC, m.id_mensaje DESC LIMIT 1) ult ON TRUE
            WHERE cv.id_cliente=$1 OR p.id_usuario=$1 ORDER BY actividad DESC
            """, uid);
    }

    Map<String, Object> conversacionPorId(Object id) {
        return one("""
            SELECT cv.id_conversacion AS id, cv.estado, cv.id_servicio AS servicio_id, s.nombre AS servicio,
            cv.id_cliente AS cliente_id, uc.nombre||' '||uc.apellido AS cliente,
            cv.id_profesional AS profesional_id, p.id_usuario AS profesional_usuario_id, up.nombre||' '||up.apellido AS profesional FROM conversaciones cv
            JOIN usuarios uc ON uc.id_usuario=cv.id_cliente
            JOIN profesionales p ON p.id_profesional=cv.id_profesional
            JOIN usuarios up ON up.id_usuario=p.id_usuario
            LEFT JOIN servicios s ON s.id_servicio=cv.id_servicio WHERE cv.id_conversacion=$1
            """, id);
    }

    Map<String, Object> conversacionServicioDe(Object servicioId, Object proId) {
        return one("""
            SELECT 1 AS x FROM servicios WHERE id_servicio=$1 AND id_profesional=$2
            """, servicioId, proId);
    }

    Map<String, Object> conversacionProfesionalActivo(Object proId) {
        return one("""
            SELECT p.id_usuario AS usuario_id FROM profesionales p JOIN usuarios u ON u.id_usuario=p.id_usuario WHERE p.id_profesional=$1 AND p.estado<>'inactivo' AND u.estado='activo'
            """, proId);
    }

    Map<String, Object> mensajeEnviar(Object convId, Object uid, Object contenido) {
        return one("""
            INSERT INTO mensajes(id_conversacion,id_remitente,contenido) VALUES($1,$2,$3) RETURNING id_mensaje AS id, id_remitente AS remitente_id, contenido, fecha_envio AS creado_en
            """, convId, uid, contenido);
    }

    @Transactional
    public Map<String, Object> usuarioRegistrar(String nombre, String apellido, String correo,
                                                String telefono, String dni, String hash, String rol) {
        var usuario = one("""
            INSERT INTO usuarios(nombre,apellido,email,telefono,dni,password_hash,rol) VALUES($1,$2,$3,$4,$5,$6,$7)
            RETURNING id_usuario AS id,nombre,apellido,email AS correo,rol
            """, nombre, apellido, correo, telefono, dni, hash, rol);
        if ("profesional".equals(rol)) profesionalAsegurar(usuario.get("id"));
        return usuario;
    }

    Map<String, Object> usuarioEditar(long id, Map<String, Object> datos) {
        return one("""
            UPDATE usuarios SET nombre=COALESCE($2,nombre), apellido=COALESCE($3,apellido),
              telefono=COALESCE($4,telefono), email=COALESCE($5,email), dni=COALESCE($6,dni)
            WHERE id_usuario=$1 RETURNING id_usuario AS id,nombre,apellido,email AS correo,telefono,dni,rol,
              (SELECT id FROM fotos_usuario WHERE usuario=usuarios.id_usuario) AS foto_id
            """, id, datos.get("nombre"), datos.get("apellido"), datos.get("telefono"), datos.get("correo"), datos.get("dni"));
    }

    @Transactional
    public String recuperacionPasswordCrear(Object uid) {
        one("SELECT id_usuario FROM usuarios WHERE id_usuario=$1 FOR UPDATE", uid);
        write("UPDATE recuperacion_password SET usado=TRUE WHERE id_usuario=$1 AND NOT usado", uid);
        return one("""
            INSERT INTO recuperacion_password(id_usuario,fecha_expiracion)
            VALUES($1,CURRENT_TIMESTAMP + interval '1 hour') RETURNING token
            """, uid).get("token").toString();
    }

    @Transactional
    public boolean recuperacionPasswordConsumir(String token, String hash) {
        var vigente = recuperacionPasswordVigente(token);
        if (vigente == null) return false;
        Object uid = vigente.get("usuario_id");
        one("SELECT id_usuario FROM usuarios WHERE id_usuario=$1 FOR UPDATE", uid);
        var fila = one("""
            UPDATE recuperacion_password SET usado=TRUE
            WHERE token=$1::uuid AND NOT usado AND fecha_expiracion > CURRENT_TIMESTAMP
            RETURNING id_usuario
            """, token);
        if (fila == null) return false;
        usuarioCambiarPassword(uid, hash);
        return true;
    }

    Object profesionalAsegurar(Object uid) {
        write("INSERT INTO profesionales(id_usuario,estado) VALUES($1,'pendiente') ON CONFLICT(id_usuario) DO NOTHING", uid);
        return one("SELECT id_profesional AS id FROM profesionales WHERE id_usuario=$1", uid).get("id");
    }

    @Transactional
    public void profesionalEditar(long id, Map<String, Object> p, List<String> ubicacion) {
        write("""
            UPDATE profesionales SET titulo=COALESCE($2,titulo), descripcion=COALESCE($3,descripcion),
              experiencia_anios=COALESCE($4,experiencia_anios) WHERE id_profesional=$1
            """, id, p.get("titulo"), p.get("descripcion"), p.get("experiencia_anios"));
        if (ubicacion != null) {
            write("""
                INSERT INTO ubicaciones_profesional(id_profesional,direccion,distrito,provincia,departamento)
                VALUES($1,$2,$3,$4,$5) ON CONFLICT(id_profesional) DO UPDATE SET
                direccion=EXCLUDED.direccion,distrito=EXCLUDED.distrito,provincia=EXCLUDED.provincia,
                departamento=EXCLUDED.departamento,fecha_actualizacion=CURRENT_TIMESTAMP
                """, id, ubicacion.get(0), ubicacion.get(1), ubicacion.get(2), ubicacion.get(3));
        }
    }

    void profesionalWhatsapp(long id, String whatsapp) {
        write("DELETE FROM contactos_profesional WHERE id_profesional=$1 AND tipo_contacto='whatsapp'", id);
        if (!whatsapp.isBlank()) write("""
            INSERT INTO contactos_profesional(id_profesional,tipo_contacto,valor,es_principal)
            VALUES($1,'whatsapp',$2,FALSE)
            """, id, whatsapp);
    }

    Map<String, Object> servicioEditar(long id, long proId, Map<String, Object> d) {
        return one("""
            UPDATE servicios SET nombre=COALESCE($3,nombre),descripcion=COALESCE($4,descripcion),
            precio=COALESCE($5,precio),duracion_minutos=COALESCE($6,duracion_minutos),
            estado=COALESCE($7,estado),id_categoria=COALESCE($8,id_categoria)
            WHERE id_servicio=$1 AND id_profesional=$2
            RETURNING id_servicio AS id,nombre,precio,duracion_minutos AS duracion,(estado='activo') AS activo
            """, id, proId, d.get("nombre"), d.get("descripcion"), d.get("precio"),
            d.get("duracion"), d.get("estado"), d.get("categoria_id"));
    }

    List<Map<String, Object>> servicioBuscar(Map<String, String> filtros) {
        StringBuilder sql = new StringBuilder("""
            SELECT s.id_servicio AS id,(SELECT id FROM fotos_servicio WHERE servicio=s.id_servicio AND posicion=0) AS foto_id,s.nombre,s.precio,s.duracion_minutos AS duracion,c.nombre AS categoria,
            p.id_profesional AS profesional_id,u.nombre||' '||u.apellido AS profesional,ub.provincia AS ciudad,
            (p.estado='activo') AS verificado,ROUND(p.calificacion_promedio,1) AS calificacion,
            p.cantidad_calificaciones AS resenas
            FROM servicios s JOIN categorias_servicio c ON c.id_categoria=s.id_categoria
            JOIN profesionales p ON p.id_profesional=s.id_profesional
            JOIN usuarios u ON u.id_usuario=p.id_usuario
            LEFT JOIN ubicaciones_profesional ub ON ub.id_profesional=p.id_profesional
            WHERE s.estado='activo' AND c.estado AND p.estado<>'inactivo' AND u.estado='activo'
            """);
        List<Object> valores = new ArrayList<>();
        agregarTexto(sql, valores, filtros.get("texto"),
            "(s.nombre ILIKE @ OR c.nombre ILIKE @ OR (u.nombre||' '||u.apellido) ILIKE @)");
        agregarTexto(sql, valores, filtros.get("ciudad"),
            "(ub.provincia ILIKE @ OR ub.distrito ILIKE @ OR ub.departamento ILIKE @)");
        agregarNumero(sql, valores, filtros.get("precioMin"), "s.precio >= ");
        agregarNumero(sql, valores, filtros.get("precioMax"), "s.precio <= ");
        agregarNumero(sql, valores, filtros.get("categoria"), "c.id_categoria = ");
        agregarNumero(sql, valores, filtros.get("antiguedad"), "p.experiencia_anios >= ");
        agregarNumero(sql, valores, filtros.get("calificacion"), "p.calificacion_promedio >= ");
        sql.append(" ORDER BY p.calificacion_promedio DESC,s.precio ASC,s.id_servicio LIMIT 50");
        return rows(sql.toString(), valores.toArray());
    }

    private void agregarTexto(StringBuilder sql, List<Object> valores, String valor, String condicion) {
        if (valor == null || valor.isBlank()) return;
        valores.add(pattern(valor));
        sql.append(" AND ").append(condicion.replace("@", "$" + valores.size()));
    }

    private void agregarNumero(StringBuilder sql, List<Object> valores, String valor, String condicion) {
        if (valor == null || valor.isBlank()) return;
        try {
            valores.add(new BigDecimal(valor));
            sql.append(" AND ").append(condicion).append("$").append(valores.size());
        } catch (NumberFormatException ignored) {
            // Un filtro numérico inválido se omite, como en el buscador original.
        }
    }

    @Transactional
    public void disponibilidadProfesionalReemplazar(long proId, List<Map<String, Object>> horarios) {
        one("SELECT id_profesional FROM profesionales WHERE id_profesional=$1 FOR UPDATE", proId);
        write("DELETE FROM disponibilidad_profesional WHERE id_profesional=$1", proId);
        for (var horario : horarios) {
            write("""
                INSERT INTO disponibilidad_profesional(id_profesional,dia_semana,hora_inicio,hora_fin)
                VALUES($1,$2,$3::time,$4::time)
                """, proId, horario.get("dia"), horario.get("desde"), horario.get("hasta"));
        }
    }

    boolean reservaYaPaso(String fecha, String hora) {
        return Boolean.TRUE.equals(one("""
            SELECT (($1::date + $2::time) AT TIME ZONE 'America/Lima') <= CURRENT_TIMESTAMP AS paso
            """, fecha, hora).get("paso"));
    }

    @Transactional
    public Map<String, Object> conversacionIniciar(long cliente, long profesional, Long servicio) {
        one("SELECT id_profesional FROM profesionales WHERE id_profesional=$1 FOR UPDATE", profesional);
        var previa = one("""
            SELECT id_conversacion AS id FROM conversaciones WHERE id_cliente=$1 AND id_profesional=$2
            AND id_servicio IS NOT DISTINCT FROM $3::bigint AND estado='activa' LIMIT 1
            """, cliente, profesional, servicio);
        return previa != null ? previa : one("""
            INSERT INTO conversaciones(id_cliente,id_profesional,id_servicio) VALUES($1,$2,$3)
            RETURNING id_conversacion AS id
            """, cliente, profesional, servicio);
    }

    Object conversacionSinLeer(long uid) {
        return one("""
            SELECT COUNT(*) AS n FROM mensajes m JOIN conversaciones cv ON cv.id_conversacion=m.id_conversacion
            JOIN profesionales p ON p.id_profesional=cv.id_profesional
            WHERE NOT m.leido AND m.id_remitente<>$1 AND (cv.id_cliente=$1 OR p.id_usuario=$1)
            """, uid).get("n");
    }

    @Transactional
    public List<Map<String, Object>> mensajeListar(Object conversacion, long uid) {
        write("""
            UPDATE mensajes SET leido=TRUE,fecha_lectura=CURRENT_TIMESTAMP
            WHERE id_conversacion=$1 AND id_remitente<>$2 AND NOT leido
            """, conversacion, uid);
        return rows("""
            SELECT id_mensaje AS id,id_remitente AS remitente_id,contenido,fecha_envio AS creado_en
            FROM mensajes WHERE id_conversacion=$1 ORDER BY fecha_envio,id_mensaje
            """, conversacion);
    }

    Map<String, Object> resumenCliente(long uid) {
        var resumen = one("""
            SELECT COUNT(*) FILTER (WHERE estado IN ('pendiente','aceptada')) AS activos,COUNT(*) AS total
            FROM reservas WHERE id_cliente=$1
            """, uid);
        resumen.put("recientes", reservaPorCliente(uid).stream().limit(5).toList());
        return resumen;
    }

    Map<String, Object> resumenProfesional(long proId) {
        return one("""
            SELECT (SELECT COUNT(*) FROM servicios WHERE id_profesional=$1 AND estado='activo') AS servicios_activos,
            (SELECT COUNT(*) FROM reservas WHERE id_profesional=$1 AND estado='pendiente') AS solicitudes_pendientes,
            COALESCE((SELECT ROUND(calificacion_promedio,1) FROM profesionales WHERE id_profesional=$1),0) AS calificacion
            """, proId);
    }

    Map<String, Object> resumenAdmin() {
        return one("""
            SELECT (SELECT COUNT(*) FROM usuarios WHERE estado='activo') AS usuarios_activos,
            (SELECT COUNT(*) FROM profesionales WHERE estado='activo') AS profesionales_verificados,
            (SELECT COUNT(*) FROM documentos_profesional WHERE estado_validacion='pendiente') AS documentos_pendientes,
            (SELECT COUNT(*) FROM reservas WHERE
            date_trunc('month', fecha_solicitud AT TIME ZONE 'America/Lima') =
            date_trunc('month', CURRENT_TIMESTAMP AT TIME ZONE 'America/Lima')) AS reservas_mes
            """);
    }
}
