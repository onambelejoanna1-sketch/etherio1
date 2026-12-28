package cm.ensp.factures.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.util.HtmlUtils;

import java.sql.SQLException;

/** Affiche le message métier renvoyé par la base (SIGNAL, contraintes). */
@ControllerAdvice
public class Erreurs {
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<String> base(DataAccessException e, HttpServletRequest request) {
        Throwable cause = e.getMostSpecificCause();
        String message = "Opération refusée par la base de données (valeur en double, manquante ou invalide).";
        if (cause instanceof SQLException sql && "45000".equals(sql.getSQLState())) message = sql.getMessage();
        if (request.getRequestURI().contains("/editeur/"))
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).header("Content-Type", "text/plain;charset=UTF-8").body(message);
        String page = "<!doctype html><meta charset='UTF-8'><link rel='stylesheet' href='/style.css'><main><div class='card'>"
                + "<p class='error'>" + HtmlUtils.htmlEscape(message, "UTF-8") + "</p><a href='javascript:history.back()'>Retour</a></div></main>";
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).header("Content-Type", "text/html;charset=UTF-8").body(page);
    }
}
