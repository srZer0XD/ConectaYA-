package pe.conectaya;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.http.ResponseEntity;

final class Datos {
    private Datos() {}

    static String txt(Object v) {
        return v == null ? "" : v.toString().strip();
    }

    static Object opcional(Map<String, Object> b, String campo) {
        return b.containsKey(campo) ? txt(b.get(campo)) : null;
    }

    static void exigir(Map<String, ?> b, String... campos) {
        for (String campo : campos) {
            if (txt(b.get(campo)).isEmpty()) throw new Fallo(400, "Falta el campo: " + campo);
        }
    }

    static long entero(Object v, long min, long max, String mensaje) {
        try {
            long n = new BigDecimal(txt(v)).longValueExact();
            if (n >= min && n <= max) return n;
        } catch (NumberFormatException | ArithmeticException ignored) {
            // Se devuelve el mensaje del campo que falló.
        }
        throw new Fallo(400, mensaje);
    }

    static long id(Object v) {
        return entero(v, 1, Long.MAX_VALUE, "Identificador inválido");
    }

    static boolean coincide(Object objeto, Long id) {
        return id != null && objeto instanceof Number numero && numero.longValue() == id;
    }

    static String limitar(Object v, int max) {
        String texto = txt(v);
        int longitud = texto.codePointCount(0, texto.length());
        return texto.substring(0, texto.offsetByCodePoints(0, Math.min(longitud, max)));
    }

    static String hora(Object v) {
        String hora = txt(v);
        if (!hora.matches("([01]\\d|2[0-3]):[0-5]\\d")) throw new Fallo(400, "Usa horas con el formato HH:MM");
        return hora;
    }

    static <T> T encontrado(T objeto, String mensaje) {
        if (objeto == null) throw new Fallo(404, mensaje);
        return objeto;
    }

    static ResponseEntity<Object> creado(Object cuerpo) {
        return ResponseEntity.status(201).body(cuerpo);
    }
}
