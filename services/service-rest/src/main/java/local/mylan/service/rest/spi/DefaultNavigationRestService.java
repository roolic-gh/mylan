/*
 * Copyright 2026 Ruslan Kashapov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package local.mylan.service.rest.spi;

import static local.mylan.transport.api.UserContext.userIdFrom;

import java.util.List;
import local.mylan.service.api.NavigationService;
import local.mylan.service.api.exceptions.UnauthenticatedException;
import local.mylan.service.api.exceptions.UnauthorizedException;
import local.mylan.service.api.model.Device;
import local.mylan.service.api.model.DeviceAccount;
import local.mylan.service.api.model.DeviceAccountLockState;
import local.mylan.service.api.model.DeviceAccountState;
import local.mylan.service.api.model.NavDirectory;
import local.mylan.service.api.model.NavResourceBookmark;
import local.mylan.service.api.model.NavResourceShare;
import local.mylan.service.rest.api.NavigationRestService;
import local.mylan.service.rest.api.ShortcutResponse;
import local.mylan.service.rest.api.UnlockRequest;
import local.mylan.transport.api.UserContext;

public class DefaultNavigationRestService implements NavigationRestService {

    private final NavigationService navigationService;

    public DefaultNavigationRestService(final NavigationService navigationService) {
        this.navigationService = navigationService;
    }

    @Override
    public List<Device> listDevices() {
        return navigationService.listDevices();
    }

    @Override
    public List<DeviceAccount> listDeviceAccounts(final UserContext userCtx) {
        final var userId = userIdFrom(userCtx);
        if (userId == null) {
            return List.of();
        }
        return navigationService.listUserDeviceAccounts(userId);
    }

    @Override
    public DeviceAccount validateAccount(final DeviceAccount account, final UserContext userCtx) {
        if (userIdFrom(userCtx) == null) {
            throw new UnauthenticatedException("Guest isn't allowed to validate account.");
        }
        final var validated = navigationService.validateAccount(account);
        if (validated.getState() != DeviceAccountState.VALID) {
            throw new UnauthorizedException("Account credentials are invalid.");
        }
        return validated;
    }

    @Override
    public DeviceAccount unlockAccount(final Integer accountId, final UnlockRequest unlockRequest,
        final UserContext userCtx) {

        final var key = unlockRequest.getKey();
        if (key == null) {
            throw new IllegalArgumentException("Key value is required");
        }
        final var result = navigationService.unlockAccount(userIdFrom(userCtx), accountId, key);
        if (result.getLockState() == DeviceAccountLockState.LOCKED) {
            throw new IllegalArgumentException("Unlock key is invalid");
        }
        return result;
    }

    @Override
    public DeviceAccount lockAccount(final Integer accountId, final UserContext userCtx) {
        return navigationService.lockAccount(userIdFrom(userCtx), accountId);
    }

    @Override
    public List<NavResourceShare> listShares(final UserContext userCtx) {
        return navigationService.listShares(userIdFrom(userCtx));
    }

    @Override
    public List<NavResourceShare> listUserShares(final UserContext userCtx) {
        return navigationService.listUserShares(userIdFrom(userCtx));
    }

    @Override
    public NavResourceShare getUserShare(final Long shareId, final UserContext userCtx) {
        return navigationService.getUserShare(userIdFrom(userCtx), shareId);
    }

    @Override
    public List<NavResourceBookmark> listUserBookmarks(final UserContext userCtx) {
        return navigationService.listUserBookmarks(userIdFrom(userCtx));
    }

    @Override
    public NavResourceBookmark getUserBookmark(final Long bookmarkId, final UserContext userCtx) {
        return navigationService.getUserBookmark(userIdFrom(userCtx), bookmarkId);
    }

    @Override
    public NavDirectory readDirByAccount(final Integer accountId, final String path, final UserContext userCtx) {
        return navigationService.readDeviceDirectoryByAccount(userIdFrom(userCtx), accountId, path);
    }

    @Override
    public NavDirectory readDirByShare(final Long shareId, final String path, final UserContext userCtx) {
        return navigationService.readDeviceDirectoryByShare(userIdFrom(userCtx), shareId, path);
    }

    @Override
    public NavDirectory readDirByBookmark(final Long bookmarkId, final String path, final UserContext userCtx) {
        return navigationService.readDeviceDirectoryByBookmark(userIdFrom(userCtx), bookmarkId, path);
    }

    @Override
    public ShortcutResponse shortcutByAccount(final Integer accountId, final String path) {
        return new ShortcutResponse(navigationService.createShortcutByAccount(accountId, path));
    }

    @Override
    public ShortcutResponse shortcutByShare(final Long shareId, final String path) {
        return new ShortcutResponse(navigationService.createShortcutByShare(shareId, path));
    }

    @Override
    public ShortcutResponse shortcutByBookmark(final Long bookmarkId, final String path) {
        return new ShortcutResponse(navigationService.createShortcutByBookmark(bookmarkId, path));
    }
}
