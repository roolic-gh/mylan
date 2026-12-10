/*
 * Copyright 2025 Ruslan Kashapov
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
package local.mylan.service.api;

import java.util.List;
import local.mylan.service.api.model.Device;
import local.mylan.service.api.model.DeviceAccount;
import local.mylan.service.api.model.NavDirectory;
import local.mylan.service.api.model.NavResourceBookmark;
import local.mylan.service.api.model.NavResourceShare;
import local.mylan.transport.api.streams.StreamSourceProvider;

public interface NavigationService extends StreamSourceProvider {

    List<Device> listDevices();

    List<DeviceAccount> listUserDeviceAccounts(Integer userId);

    DeviceAccount unlockAccount(Integer userId, Integer accountId, String key);

    DeviceAccount lockAccount(Integer userId, Integer accountId);

    DeviceAccount validateAccount(DeviceAccount account);

    NavResourceShare getUserShare(Integer userId, Long shareId);

    List<NavResourceShare> listShares(Integer userId);

    List<NavResourceShare> listUserShares(Integer userId);

    NavResourceBookmark getUserBookmark(Integer userId, Long bookmarkId);

    List<NavResourceBookmark> listUserBookmarks(Integer userId);

    NavDirectory readDeviceDirectoryByAccount(Integer userId, Integer accountId, String path);

    NavDirectory readDeviceDirectoryByShare(Integer userId, Long shareId, String path);

    NavDirectory readDeviceDirectoryByBookmark(Integer userId, Long bookmarkId, String path);

    String createShortcutByAccount(Integer accountId, String path);

    String createShortcutByShare(Long shareId, String path);

    String createShortcutByBookmark(Long bookmarkId, String path);

    default void stop() {
    }
}
