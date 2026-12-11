package com.interviewprep.worker.language;

import com.interviewprep.contract.Language;
import com.interviewprep.worker.config.WorkerProperties;
import java.util.EnumMap;
import java.util.Map;
import org.springframework.stereotype.Component;

/** Registry of supported languages. */
@Component
public class LanguageProfiles {

    private final Map<Language, LanguageProfile> profiles = new EnumMap<>(Language.class);

    public LanguageProfiles(WorkerProperties properties) {
        int minMemory = properties.sandbox().minContainerMemoryMb();
        register(new JavaProfile(properties.images().java(), minMemory));
        register(new PythonProfile(properties.images().python(), minMemory));
    }

    private void register(LanguageProfile profile) {
        profiles.put(profile.language(), profile);
    }

    public LanguageProfile of(Language language) {
        LanguageProfile profile = profiles.get(language);
        if (profile == null) {
            throw new IllegalArgumentException("Unsupported language: " + language);
        }
        return profile;
    }
}
