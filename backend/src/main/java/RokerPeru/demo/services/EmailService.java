
package RokerPeru.demo.services;

import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class EmailService {

    // Herramienta de Spring que se encarga de enviar el correo
    private final JavaMailSender mailSender;
    // Correo desde el que se envía
    @Value("${spring.mail.username}")
    private String remitente;
    // Nombre de la empresa
    @Value("${empresa.razon-social}")
    private String razonSocial;
    // Método original: se conserva para no afectar otros módulos
    public void enviarComprobante(
            String correo,
            String nombre,
            String operacion,
            String numeroComprobante,
            ComprobantePdfService.ComprobantePdf pdf
    ) {
        enviarComprobante(
                correo,
                nombre,
                operacion,
                numeroComprobante,
                pdf,
                null
        );
    }

    // Nuevo método: permite enviar también el código de entrega
    public void enviarComprobante(
            String correo,
            String nombre,
            String operacion,
            String numeroComprobante,
            ComprobantePdfService.ComprobantePdf pdf,
            String codigoEntrega
    ) {

        // Si el cliente no tiene correo registrado, no se envía nada
        if (correo == null || correo.isBlank()) {
            log.warn(
                    "No se envió el comprobante {}: el cliente no tiene correo",
                    numeroComprobante
            );
            return;
        }
        try {
            // Se crea el correo y su ayudante
            MimeMessage mensaje = mailSender.createMimeMessage();
            MimeMessageHelper helper =
                    new MimeMessageHelper(mensaje, true, "UTF-8");

            // Identificar si es factura o boleta
            String tipoDoc = numeroComprobante.toUpperCase().startsWith("F")
                    ? "factura"
                    : "boleta";
            // Bloque del código de entrega (solo si existe)
            String bloqueCodigo = codigoEntrega == null
                    ? ""
                    : """
                    
                    CÓDIGO DE ENTREGA
                    
                    Su código de entrega es: %s
                    
                    Entréguelo al repartidor únicamente cuando
                    reciba su pedido. No lo comparta antes.
                    
                    """.formatted(codigoEntrega);
            // Configuración del correo
            helper.setFrom(remitente);
            helper.setTo(correo);
            helper.setSubject(
                    razonSocial + " - Su " + operacion + " ha sido aprobado"
            );
            // Cuerpo del mensaje
            helper.setText("""
                    Estimado(a) %s:
                    
                    Le informamos que su %s ha sido aprobado satisfactoriamente.
                    
                    Adjuntamos a este correo su %s electrónica N° %s en formato PDF.
                    
                    %s
                    Gracias por su preferencia.
                    
                    Atentamente,
                    %s
                    
                    Este es un mensaje automático, por favor no responda a este correo.
                    """.formatted(
                    nombre,
                    operacion,
                    tipoDoc,
                    numeroComprobante,
                    bloqueCodigo,
                    razonSocial
            ));
            // Adjuntar PDF
            helper.addAttachment(
                    pdf.nombreArchivo(),
                    new ByteArrayResource(pdf.contenido())
            );
            // Enviar correo
            mailSender.send(mensaje);
            log.info(
                    "Comprobante {} enviado a {}",
                    numeroComprobante,
                    correo
            );

        } catch (Exception e) {
            log.error(
                    "No se pudo enviar el comprobante {} a {}",
                    numeroComprobante,
                    correo,
                    e
            );
        }
    }
}
