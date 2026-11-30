package fr._42.forms;

import fr._42.annotations.HtmlForm;
import fr._42.annotations.HtmlInput;

@HtmlForm(fileName = "user_form.html", action = "/users?next=a&b", method = "post")
public final class UserForm {
    @HtmlInput(type = "text", name = "first_name",
            placeholder = "What's your <first> name?", required = true)
    private String firstName;

    @HtmlInput(type = "email", name = "email", placeholder = "Email address")
    private String email;
}
