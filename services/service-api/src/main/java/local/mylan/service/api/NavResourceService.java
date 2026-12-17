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
import local.mylan.service.api.model.DeviceAccountWithCredentials;
import local.mylan.service.api.model.DeviceIpAddress;
import local.mylan.service.api.model.NavResourceBookmark;
import local.mylan.service.api.model.NavResourceShare;

public interface NavResourceService {

    void syncLocalDevice(String localDeviceIdentifier);

    Device getDevice(Integer deviceId);

    List<Device> getAllDevices();

    Device createDevice(Device device);

    void removeDevice(Integer deviceId);

    void addDeviceAddress(Integer deviceId, DeviceIpAddress ipAddress);

    void removeDeviceAddress(Integer deviceId, String ipAddress);

    void syncDeviceAddresses(List<Device> devices);

    void syncLocalAccount(String localAccountUsername);

    DeviceAccount getAccount(Integer accountId);

    DeviceAccountWithCredentials getAccountWithCredentials(Integer accountId);

    List<DeviceAccount> getAllAccounts();

    List<DeviceAccountWithCredentials> getAllAccountsWithCredentials();

    List<DeviceAccount> getUserAccounts(Integer userId);

    DeviceAccount createAccount(Integer userId, DeviceAccount account);

    DeviceAccount updateAccount(Integer userId, DeviceAccount account);

    void removeAccount(Integer userId, Integer accountId);

    void resetUserAccounts(Integer userId);

    List<NavResourceShare> getAllSharedResources();

    List<NavResourceShare> getSharedResources(Integer userId);

    NavResourceShare getSharedResource(Long shareId);

    void syncLocalSharedResources(List<NavResourceShare> shares);

    NavResourceShare createSharedResource(Integer userId, NavResourceShare share);

    NavResourceShare updateSharedResource(Integer userId, NavResourceShare share);

    void removeSharedResource(Integer userId, Long shareId);

    List<NavResourceBookmark> getAllBookmarks();

    List<NavResourceBookmark> getBookmarks(Integer userId);

    NavResourceBookmark getBookmark(Long bookmarkId);

    NavResourceBookmark createBookmark(Integer userId, NavResourceBookmark bookmark);

    NavResourceBookmark updateBookmark(Integer userId, NavResourceBookmark bookmark);

    void removeBookmark(Integer userId, Long bookmarkId);
}
