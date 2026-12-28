package com.ctux.ae2craftingtime.core;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;

/** CPU identity distinguishes concurrent jobs, including restored and external jobs. */
final class JobTracking {
    private final Map<Object, UUID> jobOwners = new IdentityHashMap<>();
    private final Map<Object, CraftingJobEstimate> jobEstimates = new IdentityHashMap<>();
    private final Set<Object> externalJobs = Collections.newSetFromMap(new IdentityHashMap<>());

    void clear() {
        jobOwners.clear();
        jobEstimates.clear();
        externalJobs.clear();
    }

    void clear(Object scope) {
        jobOwners.remove(scope);
        jobEstimates.remove(scope);
        externalJobs.remove(scope);
    }

    void collectScopes(Set<Object> scopes) {
        scopes.addAll(jobEstimates.keySet());
    }

    UUID owner(Object scope) {
        return jobOwners.get(scope);
    }

    void setOwner(Object scope, UUID owner) {
        if (owner == null) {
            jobOwners.remove(scope);
        } else {
            jobOwners.put(scope, owner);
        }
    }

    void setJobEstimate(Object scope, CraftingJobEstimate estimate) {
        jobEstimates.put(scope, estimate);
    }

    Optional<CraftingJobEstimate> jobEstimate(Object scope) {
        return Optional.ofNullable(jobEstimates.get(scope));
    }

    void setExternalJobEstimate(Object scope, CraftingJobEstimate estimate) {
        setJobEstimate(scope, estimate);
        externalJobs.add(scope);
    }

    boolean tracksExternalJob(Object scope) {
        return externalJobs.contains(scope);
    }

    List<Object> externalJobScopes() {
        return List.copyOf(externalJobs);
    }

    void removeJobEstimate(Object scope) {
        jobEstimates.remove(scope);
    }

    void removeJobEstimates(Predicate<Object> disabledScope) {
        jobEstimates.keySet().removeIf(disabledScope);
    }

    void rebindJobEstimate(Object previousScope, Object currentScope) {
        if (previousScope == null || currentScope == null || previousScope == currentScope) {
            return;
        }
        var estimate = jobEstimates.remove(previousScope);
        if (estimate != null) {
            jobEstimates.put(currentScope, estimate);
        }
    }
}
