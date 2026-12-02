package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "csv_import_rows")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class CsvImportRow {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private CsvImportJob job;

    @Column(name = "`row_number`", nullable = false)
    private int rowNumber;

    @Column(name = "raw_json", nullable = false, columnDefinition = "TEXT")
    private String rawJson;

    @Column(nullable = false, length = 10)
    @Builder.Default
    private String status = "VALID";

    @Column(columnDefinition = "TEXT")
    private String messages;

    @Column(name = "entity_id")
    private Long entityId;
}
