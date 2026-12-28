package com.sixdegrees.sdk.service;

/**
 * Optional entitlement provider. Only a successful purchase of this exact file
 * by this numeric user can grant access, even after a visibility change.
 */
@FunctionalInterface
public interface FilePurchasePermission {
    boolean hasPurchased(long viewerId, long fileId);
}
