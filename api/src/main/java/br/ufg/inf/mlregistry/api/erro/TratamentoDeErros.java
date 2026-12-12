package br.ufg.inf.mlregistry.api.erro;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.TypeMismatchException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Converte as exceções em respostas {@code application/problem+json} (RFC 9457). As exceções do
 * Spring MVC (JSON inválido, parâmetro com tipo errado etc.) já viram 400 pela classe base.
 */
@RestControllerAdvice
public class TratamentoDeErros extends ResponseEntityExceptionHandler {

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ProblemDetail naoEncontrado(RecursoNaoEncontradoException e) {
        return problema(HttpStatus.NOT_FOUND, "Recurso não encontrado", e.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ProblemDetail conflito(ConflitoException e) {
        return problema(HttpStatus.CONFLICT, "Conflito", e.getMessage());
    }

    /** Cadastro simultâneo que passou pela verificação do serviço e foi barrado pelo índice único. */
    @ExceptionHandler(DuplicateKeyException.class)
    ProblemDetail chaveRepetida(DuplicateKeyException e) {
        return problema(HttpStatus.CONFLICT, "Conflito", "Já existe um registro com esses dados.");
    }

    /** Duas requisições alteraram a mesma versão; vale a revisão gravada primeiro. */
    @ExceptionHandler(OptimisticLockingFailureException.class)
    ProblemDetail alteracaoConcorrente(OptimisticLockingFailureException e) {
        return problema(HttpStatus.CONFLICT, "Conflito",
                "O registro foi alterado por outra requisição. Consulte de novo e repita a operação.");
    }

    @ExceptionHandler(ParametroInvalidoException.class)
    ProblemDetail parametroInvalido(ParametroInvalidoException e) {
        return problema(HttpStatus.BAD_REQUEST, "Requisição inválida", e.getMessage());
    }

    @ExceptionHandler(TransicaoInvalidaException.class)
    ProblemDetail transicaoInvalida(TransicaoInvalidaException e) {
        return problema(HttpStatus.UNPROCESSABLE_CONTENT, "Transição de estágio inválida", e.getMessage());
    }

    /** Bean Validation: devolve 400 com o campo e a mensagem de cada erro em {@code campos}. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(MethodArgumentNotValidException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        for (FieldError erro : ex.getBindingResult().getFieldErrors()) {
            campos.putIfAbsent(erro.getField(), Objects.requireNonNullElse(erro.getDefaultMessage(), "inválido"));
        }
        ProblemDetail corpo = problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Um ou mais campos estão inválidos.");
        corpo.setProperty("campos", campos);
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHttpMessageNotReadable(HttpMessageNotReadableException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail corpo = problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "O corpo está ausente, não é um JSON válido ou tem um valor fora dos permitidos.");
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    /** Parâmetro de consulta com valor fora dos permitidos, como {@code ?estagio=XYZ}. */
    @Override
    protected ResponseEntity<Object> handleTypeMismatch(TypeMismatchException ex, HttpHeaders headers,
            HttpStatusCode status, WebRequest request) {
        ProblemDetail corpo = problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "O parâmetro " + ex.getPropertyName() + " não aceita o valor " + ex.getValue() + ".");
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    /** Parâmetro de consulta obrigatório ausente, como {@code GET /versoes} sem {@code instalacaoId}. */
    @Override
    protected ResponseEntity<Object> handleMissingServletRequestParameter(MissingServletRequestParameterException ex,
            HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        ProblemDetail corpo = problema(HttpStatus.BAD_REQUEST, "Requisição inválida",
                "Informe o parâmetro " + ex.getParameterName() + ".");
        return handleExceptionInternal(ex, corpo, headers, status, request);
    }

    private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
        ProblemDetail corpo = ProblemDetail.forStatusAndDetail(status, detalhe);
        corpo.setTitle(titulo);
        return corpo;
    }
}
