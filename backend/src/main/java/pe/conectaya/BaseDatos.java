package pe.conectaya;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.jdbc.core.JdbcTemplate;

class BaseDatos {
    private static final Pattern PARAMETRO = Pattern.compile("\\$(\\d+)");
    private final JdbcTemplate jdbc;

    BaseDatos(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    // Las consultas conservan la numeración del esquema anterior. JDBC requiere
    // un valor por cada aparición, incluso si el mismo parámetro se repite.
    private record Consulta(String sql, Object[] parametros) {}

    private Consulta preparar(String sql, Object[] valores) {
        var marcador = PARAMETRO.matcher(sql);
        var parametros = new ArrayList<>();
        while (marcador.find()) {
            parametros.add(valores[Integer.parseInt(marcador.group(1)) - 1]);
        }
        return new Consulta(marcador.replaceAll("?"), parametros.toArray());
    }

    List<Map<String, Object>> rows(String sql, Object... valores) {
        var consulta = preparar(sql, valores);
        return jdbc.query(consulta.sql(), (rs, indice) -> {
            Map<String, Object> fila = new LinkedHashMap<>();
            var columnas = rs.getMetaData();
            for (int i = 1; i <= columnas.getColumnCount(); i++) {
                Object valor = rs.getObject(i);
                if (valor instanceof Timestamp fecha) valor = fecha.toInstant().toString();
                if (valor instanceof java.sql.Date fecha) valor = fecha.toLocalDate().toString();
                if (valor instanceof java.util.UUID uuid) valor = uuid.toString();
                fila.put(columnas.getColumnLabel(i), valor);
            }
            return fila;
        }, consulta.parametros());
    }

    Map<String, Object> one(String sql, Object... valores) {
        var filas = rows(sql, valores);
        return filas.isEmpty() ? null : filas.getFirst();
    }

    void write(String sql, Object... valores) {
        var consulta = preparar(sql, valores);
        jdbc.update(consulta.sql(), consulta.parametros());
    }

    static String pattern(Object texto) {
        return "%" + texto.toString().strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
    }
}
