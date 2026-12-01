package br.ufrn.imd.sepa.business;

import java.util.List;

public record PermissionResult(boolean allowed, List<String> reasons) {

    public PermissionResult {
        reasons = List.copyOf(reasons);
    }

    public static PermissionResult approved() {
        return new PermissionResult(true, List.of());
    }

    public static PermissionResult denied(String reason) {
        return new PermissionResult(false, List.of(reason));
    }
}
