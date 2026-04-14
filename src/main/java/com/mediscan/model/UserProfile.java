
package com.mediscan.model;

public class UserProfile {
    private String userId;             
    private String firstName;
    private String lastName;
    private String preferredName;
    private Long currentAddressId;     
    private byte[] avatarImage;        

    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
    public String getFirstName() { return firstName; }
    public void setFirstName(String firstName) { this.firstName = firstName; }
    public String getLastName() { return lastName; }
    public void setLastName(String lastName) { this.lastName = lastName; }
    public String getPreferredName() { return preferredName; }
    public void setPreferredName(String preferredName) { this.preferredName = preferredName; }
    public Long getCurrentAddressId() { return currentAddressId; }
    public void setCurrentAddressId(Long currentAddressId) { this.currentAddressId = currentAddressId; }
    public byte[] getAvatarImage() { return avatarImage; }
    public void setAvatarImage(byte[] avatarImage) { this.avatarImage = avatarImage; }
}
