package RokerPeru.demo.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

@Slf4j
@Component
public class RespaldoProgramado {

    @Value("${RESPALDO_SCRIPT}")
    private String rutaScript;

    // Todos los días a las 23:50
    @Scheduled(cron = "0 50 23 * * *", zone = "America/Lima")
    public void respaldarBaseDeDatos() {
        Path script = Path.of(rutaScript);
        if (!Files.exists(script)) {
            log.error("Respaldo cancelado: no existe el script {}", script);
            return;
        }
        try {
            Process p = new ProcessBuilder("powershell.exe", "-NoProfile",
                    "-ExecutionPolicy", "Bypass", "-File", script.toString())
                    .redirectErrorStream(true).start();
            String salida = new String(p.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            if (!p.waitFor(10, TimeUnit.MINUTES)) {
                p.destroyForcibly();
                log.error("Respaldo cancelado: superó 10 minutos");
            } else if (p.exitValue() == 0) {
                log.info("Respaldo de base de datos completado: {}", salida);
            } else {
                log.error("Respaldo fallido (código {}): {}", p.exitValue(), salida);
            }
        } catch (Exception e) {
            log.error("Error al ejecutar el respaldo", e);
        }
    }
}