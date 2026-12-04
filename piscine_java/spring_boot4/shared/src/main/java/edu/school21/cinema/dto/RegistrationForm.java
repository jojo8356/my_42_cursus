package edu.school21.cinema.dto;

import edu.school21.cinema.validation.PasswordsMatch;
import edu.school21.cinema.validation.ValidPassword;

import javax.validation.constraints.Email;
import javax.validation.constraints.NotBlank;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;

@PasswordsMatch
public class RegistrationForm {
    @NotBlank(message = "{errors.required}")
    @Size(max = 80, message = "{errors.name.length}")
    private String firstName;

    @NotBlank(message = "{errors.required}")
    @Size(max = 80, message = "{errors.name.length}")
    private String lastName;

    @NotBlank(message = "{errors.required}")
    @Email(message = "{errors.email}")
    @Size(max = 254, message = "{errors.email.length}")
    private String email;

    @NotBlank(message = "{errors.required}")
    @Pattern(regexp = "^\\+\\d+\\(\\d+\\)\\d+$", message = "{errors.phone}")
    @Size(max = 32, message = "{errors.phone.length}")
    private String phone;

    @NotBlank(message = "{errors.required}")
    @ValidPassword
    private String password;

    @NotBlank(message = "{errors.required}")
    private String passwordConfirmation;

    public String getFirstName() {
        return firstName;
    }

    public void setFirstName(String firstName) {
        this.firstName = firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public void setLastName(String lastName) {
        this.lastName = lastName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public String getPasswordConfirmation() {
        return passwordConfirmation;
    }

    public void setPasswordConfirmation(String passwordConfirmation) {
        this.passwordConfirmation = passwordConfirmation;
    }
}
