package RokerPeru.demo.controller;

import RokerPeru.demo.dto.AuthDTO;
import RokerPeru.demo.services.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/** Expone el inicio de sesión, el registro público y el cierre de sesión. */
@RestController
@RequestMapping("/auth")
@CrossOrigin(origins = "http://localhost:5173")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    /** Autentica las credenciales enviadas y devuelve el token de sesión. */
    @PostMapping("/login")
    public ResponseEntity<AuthDTO.Response> login(@Valid @RequestBody AuthDTO.LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    /** Registra una cuenta de cliente desde el portal público. */
    @PostMapping("/register")
    public ResponseEntity<Void> register(@Valid @RequestBody AuthDTO.RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).build();
    }

    /** Invalida la sesión asociada al token de autorización. */
    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader("Authorization") String authHeader) {
        authService.logout(authHeader);
        return ResponseEntity.noContent().build();
    }
}