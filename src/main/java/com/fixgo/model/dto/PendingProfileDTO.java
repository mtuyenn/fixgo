package com.fixgo.model.dto;

public class PendingProfileDTO {
    private final Long profileId;
    private final String fullName;
    private final String email;
    private final String categoryName;
    private final int experienceYears;
    private final String certificate;

    public PendingProfileDTO(Long profileId, String fullName, String email, String categoryName,
                             int experienceYears, String certificate) {
        this.profileId = profileId;
        this.fullName = fullName;
        this.email = email;
        this.categoryName = categoryName;
        this.experienceYears = experienceYears;
        this.certificate = certificate;
    }

    public Long getProfileId() { return profileId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public String getCategoryName() { return categoryName; }
    public int getExperienceYears() { return experienceYears; }
    public String getCertificate() { return certificate; }
}
