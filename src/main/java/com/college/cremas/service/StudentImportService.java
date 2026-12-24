package com.college.cremas.service;

import com.college.cremas.dto.Requests.NewStudent;
import com.college.cremas.dto.Views.ImportResult;
import com.college.cremas.dto.Views.RowError;
import jakarta.validation.Validator;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Adds students from a CSV. Good rows are saved; each bad row is reported with its line number. */
@Service
public class StudentImportService {

    static final String HEADER = "name,btId,username,password,email,branch,semester";
    static final int MAX_ROWS = 2000;

    private final UserService users;
    private final Validator validator;

    public StudentImportService(UserService users, Validator validator) {
        this.users = users;
        this.validator = validator;
    }

    public ImportResult run(String csv) {
        List<String> lines = csv.lines().toList();
        if (lines.isEmpty() || !lines.get(0).replace("\uFEFF", "").replace(" ", "").equalsIgnoreCase(HEADER)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "First line must be: " + HEADER);
        }
        if (lines.size() - 1 > MAX_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At most " + MAX_ROWS + " rows per file");
        }
        // Parallel because each row needs its own deliberately slow BCrypt hash.
        List<Optional<RowError>> results = IntStream.range(1, lines.size()).parallel()
            .filter(i -> !lines.get(i).isBlank())
            .mapToObj(i -> addRow(i + 1, lines.get(i))).toList();
        List<RowError> errors = results.stream().flatMap(Optional::stream).toList();
        return new ImportResult(results.size() - errors.size(), errors);
    }

    private Optional<RowError> addRow(int row, String line) {
        List<String> f = split(line);
        if (f.size() != 7) return error(row, "expected 7 columns, found " + f.size());
        Integer semester;
        try {
            semester = Integer.valueOf(f.get(6));
        } catch (NumberFormatException e) {
            return error(row, "semester must be a number");
        }
        NewStudent student = new NewStudent(f.get(0), f.get(1), f.get(2), f.get(3), f.get(4), f.get(5), semester);
        String problems = validator.validate(student).stream()
            .map(v -> v.getPropertyPath() + " " + v.getMessage()).sorted().collect(Collectors.joining(", "));
        if (!problems.isEmpty()) return error(row, problems);
        try {
            users.createStudent(student);
            return Optional.empty();
        } catch (DataIntegrityViolationException e) {
            return error(row, "username or BT ID already exists");
        }
    }

    private static Optional<RowError> error(int row, String message) {
        return Optional.of(new RowError(row, message));
    }

    /** Splits one CSV line. Supports "quoted, values" and "" as an escaped quote; no line breaks inside a value. */
    static List<String> split(String line) {
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (ch == '"') {
                if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cur.append('"');
                    i++;
                } else {
                    quoted = !quoted;
                }
            } else if (ch == ',' && !quoted) {
                out.add(cur.toString().trim());
                cur.setLength(0);
            } else {
                cur.append(ch);
            }
        }
        out.add(cur.toString().trim());
        return out;
    }
}
