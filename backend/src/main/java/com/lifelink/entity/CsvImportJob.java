package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "csv_import_jobs")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CsvImportJob {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_user_id", nullable = false)
    private User adminUser;

    @Column(name = "target_type", nullable = false, length = 20)
    private String targetType;

    @Column(name = "original_filename")
    private String originalFilename;

    @Column(name = "total_rows")
    @Builder.Default
    private int totalRows = 0;

    @Column(name = "valid_rows")
    @Builder.Default
    private int validRows = 0;

    @Column(name = "warning_rows")
    @Builder.Default
    private int warningRows = 0;

    @Column(name = "error_rows")
    @Builder.Default
    private int errorRows = 0;

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String status = "PREVIEW";

    @Column(name = "options_json", columnDefinition = "TEXT")
    private String optionsJson;

    @Column(name = "committed_at")
    private LocalDateTime committedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    @Builder.Default
    private LocalDateTime createdAt = LocalDateTime.now();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    @Builder.Default
    private List<CsvImportRow> rows = new ArrayList<>();
}
