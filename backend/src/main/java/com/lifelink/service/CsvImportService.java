package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.Period;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class CsvImportService {

    private final CsvImportJobRepository jobRepo;
    private final UserRepository users;
    private final HospitalRepository hospitals;
    private final DonorProfileRepository donors;
    private final PasswordEncoder passwordEncoder;
    private final ObjectMapper objectMapper;

    private static final int MAX_ROWS = 2000;
    private static final int MAX_FILE_SIZE = 2 * 1024 * 1024; // 2MB
    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,6}$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9]{10}$");

    /**
     * Generate a template CSV for the given target type.
     */
    public String generateTemplate(String type) {
        String t = type.toLowerCase().trim();
        if ("hospitals".equals(t)) {
            return "name,type,registrationNo,email,phone,address,city,state,postalCode,latitude,longitude,is24x7,bloodBankPhone,emergencyContact\n" +
                   "\"Sample Hospital\",GENERAL,REG001,hospital@example.com,9876543210,\"123 Main St\",Ongole,\"Andhra Pradesh\",523001,15.5057,80.0499,true,9876543211,9876543212\n" +
                   "# Notes: type can be GOVERNMENT, PRIVATE, TRUST, BLOOD_BANK, or OTHER (GENERAL, TRAUMA_CENTER, MULTI_SPECIALTY map to PRIVATE)\n" +
                   "# is24x7 must be true or false. Phone must be 10 digits.\n";
        } else {
            return "fullName,email,phone,bloodGroup,gender,dateOfBirth,weightKg,city\n" +
                   "\"John Doe\",john@gmail.com,9876543210,A_POS,MALE,1990-01-15,70,Ongole\n" +
                   "# Notes: bloodGroup must be A_POS, A_NEG, B_POS, B_NEG, AB_POS, AB_NEG, O_POS, or O_NEG\n" +
                   "# gender must be MALE or FEMALE. Phone must be 10 digits. dateOfBirth format YYYY-MM-DD.\n";
        }
    }

    /**
     * Preview (dry run) a CSV upload. Parses, validates, stores rows in staging.
     * Returns the job with row-level validation results.
     */
    @Transactional
    public Map<String, Object> preview(String csvContent, String targetType, String filename, Long adminUserId) {
        if (csvContent == null || csvContent.length() > MAX_FILE_SIZE) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "File is empty or exceeds 2 MB limit");
        }

        // Strip BOM
        if (csvContent.startsWith("\uFEFF")) {
            csvContent = csvContent.substring(1);
        }

        String type = targetType.toLowerCase().trim();
        if (!"hospitals".equals(type) && !"donors".equals(type)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Target type must be 'hospitals' or 'donors'");
        }

        User admin = users.findById(adminUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Admin not found"));

        List<String[]> rows = parseCsv(csvContent);
        if (rows.size() < 2) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "CSV must have a header row and at least one data row");
        }

        // Skip comment rows
        rows = rows.stream().filter(r -> r.length > 0 && !r[0].startsWith("#")).collect(Collectors.toList());

        String[] headers = rows.get(0);
        List<String[]> dataRows = rows.subList(1, Math.min(rows.size(), MAX_ROWS + 1));

        if (dataRows.size() > MAX_ROWS) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "CSV exceeds maximum of " + MAX_ROWS + " rows");
        }

        CsvImportJob job = CsvImportJob.builder()
                .adminUser(admin)
                .targetType(type.toUpperCase())
                .originalFilename(filename != null ? filename : ("import-" + type + ".csv"))
                .totalRows(dataRows.size())
                .build();

        int valid = 0, warnings = 0, errors = 0;
        List<Map<String, Object>> rowResults = new ArrayList<>();

        for (int i = 0; i < dataRows.size(); i++) {
            String[] row = dataRows.get(i);
            Map<String, String> rowMap = new LinkedHashMap<>();
            for (int j = 0; j < headers.length && j < row.length; j++) {
                rowMap.put(headers[j].trim(), row[j].trim());
            }

            List<String> messages = new ArrayList<>();
            String rowStatus = validateRow(rowMap, type, messages);

            String rawJson;
            try {
                rawJson = objectMapper.writeValueAsString(rowMap);
            } catch (JsonProcessingException e) {
                rawJson = "{}";
            }

            CsvImportRow importRow = CsvImportRow.builder()
                    .job(job)
                    .rowNumber(i + 1)
                    .rawJson(rawJson)
                    .status(rowStatus)
                    .messages(messages.isEmpty() ? null : String.join("; ", messages))
                    .build();
            job.getRows().add(importRow);

            Map<String, Object> rowResult = new LinkedHashMap<>();
            rowResult.put("row", i + 1);
            rowResult.put("data", rowMap);
            rowResult.put("status", rowStatus);
            rowResult.put("messages", messages);

            if ("VALID".equals(rowStatus)) {
                valid++;
            } else if ("WARNING".equals(rowStatus)) {
                warnings++;
            } else {
                errors++;
            }

            rowResults.add(rowResult);
        }

        job.setValidRows(valid);
        job.setWarningRows(warnings);
        job.setErrorRows(errors);
        job = jobRepo.save(job);

        Map<String, Object> response = new LinkedHashMap<>();
        response.put("jobId", job.getId());
        response.put("targetType", job.getTargetType());
        response.put("filename", job.getOriginalFilename());
        response.put("totalRows", job.getTotalRows());
        response.put("validRows", valid);
        response.put("warningRows", warnings);
        response.put("errorRows", errors);
        response.put("canCommit", errors == 0);
        response.put("rows", rowResults);
        return response;
    }

    /**
     * Commit an import job, inserting entities into the database.
     */
    @Transactional
    public Map<String, Object> commit(Long jobId, Long adminUserId, Map<String, Object> options) {
        CsvImportJob job = jobRepo.findByIdAndAdminUser_Id(jobId, adminUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import job not found"));

        if (!"PREVIEW".equals(job.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Job is already " + job.getStatus().toLowerCase());
        }

        boolean skipErrors = options != null && Boolean.TRUE.equals(options.get("skipErrors"));
        boolean skipDuplicates = options != null && Boolean.TRUE.equals(options.get("skipDuplicates"));

        if (job.getErrorRows() > 0 && !skipErrors) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot commit import job with errors unless skipErrors is enabled");
        }

        int createdCount = 0;
        int skippedCount = 0;

        for (CsvImportRow row : job.getRows()) {
            if ("ERROR".equals(row.getStatus()) && !skipErrors) {
                skippedCount++;
                continue;
            }

            try {
                @SuppressWarnings("unchecked")
                Map<String, String> data = objectMapper.readValue(row.getRawJson(), Map.class);

                if ("HOSPITALS".equalsIgnoreCase(job.getTargetType())) {
                    Long hospitalId = commitHospital(data, skipDuplicates);
                    if (hospitalId != null) {
                        row.setEntityId(hospitalId);
                        createdCount++;
                    } else {
                        skippedCount++;
                    }
                } else {
                    Long donorId = commitDonor(data, skipDuplicates);
                    if (donorId != null) {
                        row.setEntityId(donorId);
                        createdCount++;
                    } else {
                        skippedCount++;
                    }
                }
            } catch (Exception e) {
                log.error("Error committing row {}: {}", row.getRowNumber(), e.getMessage());
                skippedCount++;
            }
        }

        job.setStatus("COMMITTED");
        job.setCommittedAt(LocalDateTime.now());
        if (options != null) {
            try {
                job.setOptionsJson(objectMapper.writeValueAsString(options));
            } catch (Exception ignored) {}
        }
        jobRepo.save(job);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("jobId", job.getId());
        result.put("status", "COMMITTED");
        result.put("createdCount", createdCount);
        result.put("skippedCount", skippedCount);
        result.put("totalRows", job.getTotalRows());
        return result;
    }

    /**
     * Cancel an import job preview.
     */
    @Transactional
    public Map<String, Object> cancel(Long jobId, Long adminUserId) {
        CsvImportJob job = jobRepo.findByIdAndAdminUser_Id(jobId, adminUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import job not found"));

        if (!"PREVIEW".equals(job.getStatus())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Cannot cancel job with status: " + job.getStatus());
        }

        job.setStatus("CANCELLED");
        jobRepo.save(job);

        return Map.of("jobId", job.getId(), "status", "CANCELLED");
    }

    /**
     * Get details of an import job.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getJob(Long jobId, Long adminUserId) {
        CsvImportJob job = jobRepo.findByIdAndAdminUser_Id(jobId, adminUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Import job not found"));

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("jobId", job.getId());
        res.put("targetType", job.getTargetType());
        res.put("filename", job.getOriginalFilename());
        res.put("status", job.getStatus());
        res.put("totalRows", job.getTotalRows());
        res.put("validRows", job.getValidRows());
        res.put("warningRows", job.getWarningRows());
        res.put("errorRows", job.getErrorRows());
        res.put("createdAt", job.getCreatedAt());
        res.put("committedAt", job.getCommittedAt());

        List<Map<String, Object>> rowList = new ArrayList<>();
        for (CsvImportRow r : job.getRows()) {
            Map<String, Object> rm = new LinkedHashMap<>();
            rm.put("rowNumber", r.getRowNumber());
            rm.put("status", r.getStatus());
            rm.put("messages", r.getMessages());
            rm.put("entityId", r.getEntityId());
            try {
                rm.put("data", objectMapper.readValue(r.getRawJson(), Map.class));
            } catch (Exception e) {
                rm.put("data", r.getRawJson());
            }
            rowList.add(rm);
        }
        res.put("rows", rowList);
        return res;
    }

    /**
     * List recent import jobs for an admin.
     */
    @Transactional(readOnly = true)
    public List<Map<String, Object>> listJobs(Long adminUserId) {
        return jobRepo.findByAdminUser_IdOrderByCreatedAtDesc(adminUserId).stream()
                .map(j -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("id", j.getId());
                    m.put("targetType", j.getTargetType());
                    m.put("filename", j.getOriginalFilename());
                    m.put("status", j.getStatus());
                    m.put("totalRows", j.getTotalRows());
                    m.put("validRows", j.getValidRows());
                    m.put("warningRows", j.getWarningRows());
                    m.put("errorRows", j.getErrorRows());
                    m.put("createdAt", j.getCreatedAt());
                    m.put("committedAt", j.getCommittedAt());
                    return m;
                })
                .collect(Collectors.toList());
    }

    private String validateRow(Map<String, String> row, String type, List<String> messages) {
        boolean hasError = false;
        boolean hasWarning = false;

        if ("hospitals".equals(type)) {
            String name = row.get("name");
            String registrationNo = row.get("registrationNo");
            String email = row.get("email");
            String phone = row.get("phone");
            String address = row.get("address");
            String city = row.get("city");

            if (name == null || name.isBlank()) {
                messages.add("Hospital name is required");
                hasError = true;
            }
            if (registrationNo == null || registrationNo.isBlank()) {
                messages.add("Registration number is required");
                hasError = true;
            } else if (hospitals.existsByRegistrationNo(registrationNo)) {
                messages.add("Registration number already registered: " + registrationNo);
                hasWarning = true;
            }

            if (email == null || email.isBlank()) {
                messages.add("Email is required");
                hasError = true;
            } else if (!EMAIL_PATTERN.matcher(email.trim()).matches()) {
                messages.add("Invalid email format: " + email);
                hasError = true;
            } else if (users.existsByEmail(email.trim().toLowerCase())) {
                messages.add("Email already registered: " + email);
                hasWarning = true;
            }

            if (phone == null || phone.isBlank()) {
                messages.add("Phone is required");
                hasError = true;
            } else if (!PHONE_PATTERN.matcher(phone.trim().replaceAll("[^0-9]", "")).matches()) {
                messages.add("Phone must be 10 digits");
                hasError = true;
            }

            if (address == null || address.isBlank()) {
                messages.add("Address is required");
                hasError = true;
            }
            if (city == null || city.isBlank()) {
                messages.add("City is required");
                hasError = true;
            }

            String lat = row.get("latitude");
            String lon = row.get("longitude");
            if (lat != null && !lat.isBlank()) {
                try {
                    double d = Double.parseDouble(lat);
                    if (d < -90 || d > 90) {
                        messages.add("Invalid latitude");
                        hasError = true;
                    }
                } catch (NumberFormatException e) {
                    messages.add("Latitude must be numeric");
                    hasError = true;
                }
            }
            if (lon != null && !lon.isBlank()) {
                try {
                    double d = Double.parseDouble(lon);
                    if (d < -180 || d > 180) {
                        messages.add("Invalid longitude");
                        hasError = true;
                    }
                } catch (NumberFormatException e) {
                    messages.add("Longitude must be numeric");
                    hasError = true;
                }
            }
        } else {
            String fullName = row.get("fullName");
            String email = row.get("email");
            String phone = row.get("phone");
            String bloodGroup = row.get("bloodGroup");
            String gender = row.get("gender");
            String dateOfBirth = row.get("dateOfBirth");
            String weightKg = row.get("weightKg");
            String city = row.get("city");

            if (fullName == null || fullName.isBlank()) {
                messages.add("Full name is required");
                hasError = true;
            }

            if (email == null || email.isBlank()) {
                messages.add("Email is required");
                hasError = true;
            } else if (!EMAIL_PATTERN.matcher(email.trim()).matches()) {
                messages.add("Invalid email format: " + email);
                hasError = true;
            } else if (users.existsByEmail(email.trim().toLowerCase())) {
                messages.add("Email already registered: " + email);
                hasWarning = true;
            }

            if (phone == null || phone.isBlank()) {
                messages.add("Phone is required");
                hasError = true;
            } else if (!PHONE_PATTERN.matcher(phone.trim().replaceAll("[^0-9]", "")).matches()) {
                messages.add("Phone must be 10 digits");
                hasError = true;
            }

            if (bloodGroup == null || bloodGroup.isBlank()) {
                messages.add("Blood group is required");
                hasError = true;
            } else if (parseBloodGroup(bloodGroup) == null) {
                messages.add("Invalid blood group: " + bloodGroup);
                hasError = true;
            }

            if (gender == null || gender.isBlank()) {
                messages.add("Gender is required");
                hasError = true;
            } else if (parseGender(gender) == null) {
                messages.add("Invalid gender: " + gender);
                hasError = true;
            }

            if (dateOfBirth == null || dateOfBirth.isBlank()) {
                messages.add("Date of birth is required");
                hasError = true;
            } else {
                try {
                    LocalDate dob = LocalDate.parse(dateOfBirth.trim());
                    int age = Period.between(dob, LocalDate.now()).getYears();
                    if (age < 18) {
                        messages.add("Donor must be at least 18 years old (current age: " + age + ")");
                        hasError = true;
                    } else if (age > 65) {
                        messages.add("Donor is older than standard donation limit 65 (current age: " + age + ")");
                        hasWarning = true;
                    }
                } catch (DateTimeParseException e) {
                    messages.add("Invalid dateOfBirth format (expected YYYY-MM-DD): " + dateOfBirth);
                    hasError = true;
                }
            }

            if (weightKg == null || weightKg.isBlank()) {
                messages.add("Weight is required");
                hasError = true;
            } else {
                try {
                    double w = Double.parseDouble(weightKg.trim());
                    if (w < 45.0) {
                        messages.add("Weight must be at least 45 kg for blood donation");
                        hasError = true;
                    }
                } catch (NumberFormatException e) {
                    messages.add("Weight must be numeric: " + weightKg);
                    hasError = true;
                }
            }

            if (city == null || city.isBlank()) {
                messages.add("City is required");
                hasError = true;
            }
        }

        if (hasError) return "ERROR";
        if (hasWarning) return "WARNING";
        return "VALID";
    }

    private Long commitHospital(Map<String, String> data, boolean skipDuplicates) {
        String email = data.get("email").trim().toLowerCase();
        String regNo = data.get("registrationNo").trim();

        if (users.existsByEmail(email) || hospitals.existsByRegistrationNo(regNo)) {
            if (skipDuplicates) {
                log.info("Skipping duplicate hospital email={} regNo={}", email, regNo);
                return null;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate email or registration number");
        }

        String phone = data.get("phone").trim().replaceAll("[^0-9]", "");
        String rawPassword = UUID.randomUUID().toString().substring(0, 12) + "A1!";

        User user = User.builder()
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(Role.REQUESTER)
                .enabled(true)
                .emailVerified(true)
                .emailVerifiedAt(LocalDateTime.now())
                .build();
        user = users.save(user);

        HospitalType hType = parseHospitalType(data.get("type"));
        double lat = parseDoubleOrDefault(data.get("latitude"), 15.5057);
        double lon = parseDoubleOrDefault(data.get("longitude"), 80.0499);
        boolean is24x7 = Boolean.parseBoolean(data.get("is24x7"));

        Hospital hospital = Hospital.builder()
                .user(user)
                .name(data.get("name").trim())
                .type(hType)
                .registrationNo(regNo)
                .address(data.get("address").trim())
                .city(data.get("city").trim())
                .state(data.getOrDefault("state", "Andhra Pradesh").trim())
                .postalCode(data.getOrDefault("postalCode", "523001").trim())
                .phone(phone)
                .latitude(lat)
                .longitude(lon)
                .is24x7(is24x7)
                .bloodBankPhone(data.get("bloodBankPhone"))
                .emergencyContact(data.get("emergencyContact"))
                .verified(true)
                .verifiedAt(LocalDateTime.now())
                .build();
        hospital = hospitals.save(hospital);

        return hospital.getId();
    }

    private Long commitDonor(Map<String, String> data, boolean skipDuplicates) {
        String email = data.get("email").trim().toLowerCase();
        String phone = data.get("phone").trim().replaceAll("[^0-9]", "");

        if (users.existsByEmail(email)) {
            if (skipDuplicates) {
                log.info("Skipping duplicate donor email={}", email);
                return null;
            }
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Duplicate email: " + email);
        }

        String rawPassword = UUID.randomUUID().toString().substring(0, 12) + "A1!";

        User user = User.builder()
                .email(email)
                .phone(phone)
                .passwordHash(passwordEncoder.encode(rawPassword))
                .role(Role.DONOR)
                .enabled(true)
                .emailVerified(true)
                .emailVerifiedAt(LocalDateTime.now())
                .build();
        user = users.save(user);

        BloodGroup bg = parseBloodGroup(data.get("bloodGroup"));
        Gender gender = parseGender(data.get("gender"));
        LocalDate dob = LocalDate.parse(data.get("dateOfBirth").trim());
        double weight = Double.parseDouble(data.get("weightKg").trim());

        DonorProfile donor = DonorProfile.builder()
                .user(user)
                .fullName(data.get("fullName").trim())
                .dateOfBirth(dob)
                .gender(gender)
                .bloodGroup(bg)
                .weightKg(weight)
                .city(data.get("city").trim())
                .available(true)
                .healthDeclarationOk(true)
                .reliabilityScore(100)
                .alertRadiusKm(25)
                .build();
        donor = donors.save(donor);

        return donor.getId();
    }

    private BloodGroup parseBloodGroup(String val) {
        if (val == null || val.isBlank()) return null;
        String upper = val.trim().toUpperCase().replace("+", "_POS").replace("-", "_NEG");
        if (upper.endsWith("_POS")) {
            upper = upper.replace("_POS", "_POSITIVE");
        } else if (upper.endsWith("_NEG")) {
            upper = upper.replace("_NEG", "_NEGATIVE");
        }
        try {
            return BloodGroup.valueOf(upper);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private Gender parseGender(String val) {
        if (val == null || val.isBlank()) return null;
        String upper = val.trim().toUpperCase();
        try {
            return Gender.valueOf(upper);
        } catch (IllegalArgumentException e) {
            return switch (upper) {
                case "M", "MAN" -> Gender.MALE;
                case "F", "WOMAN" -> Gender.FEMALE;
                case "O" -> Gender.OTHER;
                default -> null;
            };
        }
    }

    private HospitalType parseHospitalType(String val) {
        if (val == null || val.isBlank()) return HospitalType.OTHER;
        String upper = val.trim().toUpperCase();
        try {
            return HospitalType.valueOf(upper);
        } catch (IllegalArgumentException e) {
            return switch (upper) {
                case "GENERAL", "MULTI_SPECIALTY", "TRAUMA_CENTER" -> HospitalType.PRIVATE;
                case "BLOOD_BANK" -> HospitalType.BLOOD_BANK;
                case "GOVERNMENT" -> HospitalType.GOVERNMENT;
                case "TRUST" -> HospitalType.TRUST;
                default -> HospitalType.OTHER;
            };
        }
    }

    private double parseDoubleOrDefault(String val, double defaultVal) {
        if (val == null || val.isBlank()) return defaultVal;
        try {
            return Double.parseDouble(val.trim());
        } catch (NumberFormatException e) {
            return defaultVal;
        }
    }

    private List<String[]> parseCsv(String text) {
        List<String[]> rows = new ArrayList<>();
        if (text == null || text.isBlank()) return rows;

        List<String> currentRow = new ArrayList<>();
        StringBuilder currentField = new StringBuilder();
        boolean inQuotes = false;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);

            if (c == '"') {
                if (inQuotes && i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    currentField.append('"');
                    i++;
                } else {
                    inQuotes = !inQuotes;
                }
            } else if (c == ',' && !inQuotes) {
                currentRow.add(currentField.toString().trim());
                currentField.setLength(0);
            } else if ((c == '\n' || c == '\r') && !inQuotes) {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                currentRow.add(currentField.toString().trim());
                currentField.setLength(0);
                if (!currentRow.isEmpty() && !(currentRow.size() == 1 && currentRow.get(0).isEmpty())) {
                    rows.add(currentRow.toArray(new String[0]));
                }
                currentRow = new ArrayList<>();
            } else {
                currentField.append(c);
            }
        }

        if (currentField.length() > 0 || !currentRow.isEmpty()) {
            currentRow.add(currentField.toString().trim());
            if (!currentRow.isEmpty() && !(currentRow.size() == 1 && currentRow.get(0).isEmpty())) {
                rows.add(currentRow.toArray(new String[0]));
            }
        }

        return rows;
    }
}
