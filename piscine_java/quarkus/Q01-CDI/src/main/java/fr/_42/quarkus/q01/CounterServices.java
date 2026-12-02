package fr._42.quarkus.q01;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.Dependent;
import jakarta.enterprise.context.RequestScoped;

@ApplicationScoped
class ApplicationCounterService {
    private int count;
    int next() { return ++count; }
}

@RequestScoped
class RequestCounterService {
    private int count;
    int next() { return ++count; }
}

@Dependent
class DependentCounterService {
    private int count;
    int next() { return ++count; }
}
