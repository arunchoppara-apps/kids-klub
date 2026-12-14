package com.kidsklub.shared.domain;

import com.kidsklub.shared.exception.ConflictException;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class StateTransitionTable<S extends Enum<S>> {

    private final Map<S, Set<S>> allowed;

    private StateTransitionTable(Map<S, Set<S>> allowed) {
        this.allowed = Map.copyOf(allowed);
    }

    public static <S extends Enum<S>> Builder<S> builder(Class<S> enumType) {
        return new Builder<>(enumType);
    }

    public void assertTransition(S from, S to) {
        if (from == to) {
            return;
        }
        Set<S> targets = allowed.get(from);
        if (targets == null || !targets.contains(to)) {
            throw new ConflictException("Illegal transition from " + from + " to " + to);
        }
    }

    public static final class Builder<S extends Enum<S>> {

        private final Map<S, Set<S>> map;

        private Builder(Class<S> enumType) {
            map = new EnumMap<>(enumType);
            for (S constant : enumType.getEnumConstants()) {
                map.put(constant, EnumSet.noneOf(enumType));
            }
        }

        public Builder<S> allow(S from, S... targets) {
            map.computeIfAbsent(from, k -> EnumSet.noneOf(from.getDeclaringClass())).addAll(Set.of(targets));
            return this;
        }

        public StateTransitionTable<S> build() {
            map.replaceAll((k, v) -> EnumSet.copyOf(v));
            return new StateTransitionTable<>(map);
        }
    }
}