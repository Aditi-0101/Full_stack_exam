package com.syncroom.config;

import com.syncroom.domain.entity.Track;
import com.syncroom.domain.entity.User;
import com.syncroom.domain.enums.PlatformRole;
import com.syncroom.domain.enums.TrackSourceType;
import com.syncroom.repository.TrackRepository;
import com.syncroom.repository.UserRepository;
import com.syncroom.service.DemoAudioGenerator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class SeedDataInitializer implements ApplicationRunner {

    private final TrackRepository trackRepository;
    private final UserRepository userRepository;
    private final DemoAudioGenerator demoAudioGenerator;
    private final PasswordEncoder passwordEncoder;
    private final boolean seedEnabled;
    private final String adminBootstrapUsername;
    private final String adminBootstrapPassword;

    public SeedDataInitializer(
        TrackRepository trackRepository,
        UserRepository userRepository,
        DemoAudioGenerator demoAudioGenerator,
        PasswordEncoder passwordEncoder,
        @Value("${app.seed.enabled:true}") boolean seedEnabled,
        @Value("${ADMIN_BOOTSTRAP_USERNAME:}") String adminBootstrapUsername,
        @Value("${ADMIN_BOOTSTRAP_PASSWORD:}") String adminBootstrapPassword
    ) {
        this.trackRepository = trackRepository;
        this.userRepository = userRepository;
        this.demoAudioGenerator = demoAudioGenerator;
        this.passwordEncoder = passwordEncoder;
        this.seedEnabled = seedEnabled;
        this.adminBootstrapUsername = adminBootstrapUsername;
        this.adminBootstrapPassword = adminBootstrapPassword;
    }

    @Override
    public void run(ApplicationArguments args) throws Exception {
        if (!seedEnabled) {
            return;
        }

        if (!adminBootstrapUsername.isBlank() && !adminBootstrapPassword.isBlank()
            && !userRepository.existsByUsernameIgnoreCase(adminBootstrapUsername)) {
            User admin = new User();
            admin.setUsername(adminBootstrapUsername.trim());
            admin.setEmail(adminBootstrapUsername.trim().toLowerCase() + "@syncroom.local");
            admin.setDisplayName("Platform Admin");
            admin.setPasswordHash(passwordEncoder.encode(adminBootstrapPassword));
            admin.setPlatformRole(PlatformRole.ADMIN);
            admin.setEnabled(true);
            userRepository.save(admin);
        }

        demoAudioGenerator.ensureDemoTrackFile("midnight-horizon.wav", new double[]{220.0, 261.63, 196.0, 174.61}, 96, 60);
        demoAudioGenerator.ensureDemoTrackFile("solar-drift.wav", new double[]{246.94, 293.66, 220.0, 196.0}, 108, 60);
        demoAudioGenerator.ensureDemoTrackFile("velvet-echoes.wav", new double[]{196.0, 220.0, 261.63, 293.66}, 90, 60);
        demoAudioGenerator.ensureDemoTrackFile("neon-pulse.wav", new double[]{261.63, 329.63, 293.66, 246.94}, 120, 60);

        if (trackRepository.count() == 0) {
            saveDemoTrack("Midnight Horizon", "Aether Synth", "Nocturne Sessions", 60_000L, "/api/audio/midnight-horizon.wav");
            saveDemoTrack("Solar Drift", "Kinetix", "Daybreak EP", 60_000L, "/api/audio/solar-drift.wav");
            saveDemoTrack("Velvet Echoes", "Loom & Tide", "Warm Analog", 60_000L, "/api/audio/velvet-echoes.wav");
            saveDemoTrack("Neon Pulse", "Circuitry", "Late Night FM", 60_000L, "/api/audio/neon-pulse.wav");
        }
    }

    private void saveDemoTrack(String title, String artist, String album, long durationMs, String url) {
        Track t = new Track();
        t.setTitle(title);
        t.setArtist(artist);
        t.setAlbum(album);
        t.setDuration(durationMs);
        t.setAudioSourceUrl(url);
        t.setSourceType(TrackSourceType.DEMO);
        trackRepository.save(t);
    }
}
