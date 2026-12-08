package com.jpoe.service;

import com.jpoe.domain.RunRecord;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
public class RunHistoryService {

    private static final Path SAVE_FILE = Path.of("jpoe-runs.csv");

    public void recordRun(RunRecord record) {
        String line = String.format("%s,%b,%.2f,%d,%d,%d%n",
                record.timestamp(),
                record.victory(),
                record.durationSeconds(),
                record.kills(),
                record.playerLevel(),
                record.damageDealt());
        try {
            if (!Files.exists(SAVE_FILE)) {
                Files.writeString(SAVE_FILE, "timestamp,victory,durationSeconds,kills,playerLevel,damageDealt\n");
            }
            Files.writeString(SAVE_FILE, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            log.warn("Could not save run history: {}", e.getMessage());
        }
    }

    public List<RunRecord> loadRuns() {
        List<RunRecord> runs = new ArrayList<>();
        if (!Files.exists(SAVE_FILE)) {
            return runs;
        }
        try {
            List<String> lines = Files.readAllLines(SAVE_FILE);
            for (int i = 1; i < lines.size(); i++) {
                String[] p = lines.get(i).split(",");
                if (p.length >= 6) {
                    runs.add(new RunRecord(
                            p[0],
                            Boolean.parseBoolean(p[1]),
                            Float.parseFloat(p[2]),
                            Integer.parseInt(p[3]),
                            Integer.parseInt(p[4]),
                            Integer.parseInt(p[5])
                    ));
                }
            }
        } catch (Exception e) {
            log.warn("Could not read run history: {}", e.getMessage());
        }
        return runs;
    }

    public Optional<RunRecord> getBestVictory() {
        return loadRuns().stream()
                .filter(RunRecord::victory)
                .min(Comparator.comparingDouble(RunRecord::durationSeconds));
    }
}
