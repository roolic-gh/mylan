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
package local.mylan.service.test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import local.mylan.service.api.model.Device;
import local.mylan.service.api.model.DeviceAccount;
import local.mylan.service.api.model.DeviceAccountLockState;
import local.mylan.service.api.model.DeviceAccountState;
import local.mylan.service.api.model.DeviceAccountWithCredentials;
import local.mylan.service.api.model.DeviceIpAddress;
import local.mylan.service.api.model.DeviceProtocol;
import local.mylan.service.api.model.DeviceState;
import local.mylan.service.api.model.NavDirectory;
import local.mylan.service.api.model.NavFile;
import local.mylan.service.api.model.NavResource;
import local.mylan.service.api.model.NavResourceBookmark;
import local.mylan.service.api.model.NavResourceShare;
import local.mylan.service.api.model.ShareType;
import local.mylan.service.spi.model.EncryptedDeviceAccountWithCredentials;

public final class NavResourceTestUtils {

    private static final TestEncryptionService ENC_SVC_INSTANCE = new TestEncryptionService();
    private static final EncryptedDeviceAccountWithCredentials.Encryptor ENCRYPTOR =
        ENC_SVC_INSTANCE.credentialsEncryptor();
    private static final EncryptedDeviceAccountWithCredentials.Decryptor DECRYPTOR =
        ENC_SVC_INSTANCE.credentialsDecryptor();

    private NavResourceTestUtils() {
        // utility class
    }

    // devices

    public static Device device(final Integer deviceId, final String deviceName, final DeviceProtocol protocol,
        final List<String> ipList, final DeviceState state) {

        final var device = new Device(deviceName, protocol);
        device.setDeviceId(deviceId);
        if (ipList != null) {
            device.setIpAddresses(ipList.stream().map(DeviceIpAddress::new).toList());
        }
        device.setState(state);
        return device;
    }

    public static <K> void assertDeviceList(final List<Device> expectedList, final List<Device> actualList) {
        assertDeviceList(expectedList, actualList, Device::getDeviceId);
    }

    public static <K> void assertDeviceList(final List<Device> expectedList, final List<Device> actualList,
        final Function<Device, K> keyBuilder) {

        assertList(expectedList, actualList, keyBuilder, NavResourceTestUtils::assertDevice);
    }

    private static void assertDevice(final Device expected, final Device actual) {
        assertNotNull(actual);
        assertEquals(expected.getDeviceId(), actual.getDeviceId());
        assertEquals(expected.getIdentifier(), actual.getIdentifier());
        assertEquals(expected.getProtocol(), actual.getProtocol());
        assertDeviceIpAddresses(expected.getIpAddresses(), actual.getIpAddresses());
        assertEquals(expected.getState(), actual.getState());
    }

    private static void assertDeviceIpAddresses(final List<DeviceIpAddress> expected,
        final List<DeviceIpAddress> actual) {

        assertNotNull(actual);
        final var expectedSet = expected.stream().map(DeviceIpAddress::getIpAddress).collect(Collectors.toSet());
        final var actualSet = actual.stream().map(DeviceIpAddress::getIpAddress).collect(Collectors.toSet());
        assertEquals(expectedSet, actualSet);
    }

    // device accounts

    public static DeviceAccount deviceAccount(final Integer accountId, final Integer userId, final Integer deviceId,
        final String username) {
        return deviceAccount(accountId, userId, deviceId, username, (String) null, null);
    }

    public static DeviceAccount deviceAccount(final Integer accountId, final Integer userId, final Integer deviceId,
        final String username, final String password, final String key) {
        final var account = new DeviceAccount(deviceId, username, password, key);
        account.setAccountId(accountId);
        account.setUserId(userId);
        return account;
    }

    public static DeviceAccount deviceAccount(final Integer accountId, final Integer userId, final Integer deviceId,
        final String username, final DeviceAccountState state, final DeviceAccountLockState lockState) {
        final var account = new DeviceAccount(deviceId, username, null);
        account.setAccountId(accountId);
        account.setUserId(userId);
        account.setState(state);
        account.setLockState(lockState);
        return account;
    }

    public static DeviceAccountWithCredentials accountWithCreds(final Integer accountId, final Integer userId,
        final Device device, final String username, final String password, final String key) {
        final var account = new EncryptedDeviceAccountWithCredentials(ENCRYPTOR, DECRYPTOR, key != null);
        account.setAccountId(accountId);
        account.setUserId(userId);
        account.setDeviceId(device.getDeviceId());
        account.setDeviceIdentifier(device.getIdentifier());
        account.setUsername(username);
        account.setPassword(ENCRYPTOR.encrypt(password, key));
        return account;
    }

    public static void assertAccountList(final List<DeviceAccount> expected, final List<DeviceAccount> actual) {
        assertList(expected, actual, DeviceAccount::getAccountId, NavResourceTestUtils::assertAccount);
    }

    public static void assertAccountListWithStates(final List<DeviceAccount> expected,
        final List<DeviceAccount> actual) {
        assertList(expected, actual, DeviceAccount::getAccountId, NavResourceTestUtils::assertAccountWithStates);
    }

    public static void assertAccount(final DeviceAccount expected, final DeviceAccount actual) {
        assertAccount(expected, actual, false);
    }

    public static void assertAccountWithPassword(final DeviceAccount expected, final DeviceAccount actual) {
        assertAccount(expected, actual, true);
    }

    private static void assertAccount(final DeviceAccount expected, final DeviceAccount actual, boolean withPassword) {
        assertNotNull(actual);
        assertEquals(expected.getDeviceId(), actual.getDeviceId());
        assertEquals(expected.getUserId(), actual.getUserId());
        assertEquals(expected.getUsername(), actual.getUsername());
        if (withPassword) {
            assertEquals(expected.getPassword(), actual.getPassword());
            assertEquals(expected.getKey(), actual.getKey());
        } else {
            assertNull(actual.getPassword());
            assertNull(actual.getKey());
        }
    }

    public static void assertAccountWithStates(final DeviceAccount expected, final DeviceAccount actual) {
        assertAccount(expected, actual);
        assertEquals(expected.getState(), actual.getState());
        assertEquals(expected.getLockState(), actual.getLockState());
    }

    // shares

    public static NavResourceShare share(final Long shareId, Integer accountId, final String name, final String path,
        final boolean isFile, final ShareType shareType) {

        final var share = new NavResourceShare();
        share.setShareId(shareId);
        share.setAccountId(accountId);
        share.setName(name);
        share.setPath(path);
        share.setShareType(shareType);
        share.setFile(isFile);
        return share;
    }

    public static NavResourceShare share(final Long shareId, Integer accountId, final String name, final String path,
        final boolean isFile, final ShareType shareType, final DeviceAccountWithCredentials acc) {

        final var share = share(shareId, accountId, name, path, isFile, shareType);
        share.setDeviceIdentifier(acc.getDeviceIdentifier());
        share.setAccountUsername(acc.getUsername());
        return share;
    }

    public static void assertShareList(final List<NavResourceShare> expected, final List<NavResourceShare> actual,
        final Integer localAccountId) {

        assertList(expected, actual, NavResourceShare::getShareId, (exp, act) -> assertShare(exp, act, localAccountId));
    }

    public static void assertShareList(final List<NavResourceShare> expected, final List<NavResourceShare> actual,
        final Set<Integer> userAccountIds) {

        assertList(expected, actual, NavResourceShare::getShareId, (exp, act) -> assertShare(exp, act,
            exp.getAccountId() != null && userAccountIds.contains(exp.getAccountId())));
    }

    public static void assertShare(final NavResourceShare expected, final NavResourceShare actual,
        final Integer localAccountId) {

        assertNotNull(actual);
        assertNotNull(actual.getShareId());
        if (expected.getShareId() != null) {
            assertEquals(expected.getShareId(), actual.getShareId());
        }
        if (expected.getAccountId() == null) {
            assertEquals(localAccountId, actual.getAccountId());
        } else {
            assertEquals(expected.getAccountId(), actual.getAccountId());
        }
        if (expected.getDeviceIdentifier() != null) {
            assertEquals(expected.getDeviceIdentifier(), actual.getDeviceIdentifier());
        }
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getPath(), actual.getPath());
        assertEquals(expected.isFile(), actual.isFile());
        assertEquals(expected.getShareType(), actual.getShareType());
    }

    public static void assertShare(final NavResourceShare expected, final NavResourceShare actual,
        final boolean editable) {

        assertNotNull(actual);
        assertNotNull(actual.getShareId());
        assertEquals(expected.getShareId(), actual.getShareId());
        assertEquals(expected.getDeviceIdentifier(), actual.getDeviceIdentifier());
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.isFile(), actual.isFile());
        if (editable) {
            assertEquals(expected.getAccountId(), actual.getAccountId());
            assertEquals(expected.getAccountUsername(), actual.getAccountUsername());
            assertEquals(expected.getPath(), actual.getPath());
            assertEquals(expected.getShareType(), actual.getShareType());
        } else {
            assertNull(actual.getAccountId());
            assertNull(actual.getAccountUsername());
            assertNull(actual.getPath());
            assertNull(actual.getShareType());
        }
    }

    // bookmarks

    public static NavResourceBookmark bookmarkByAccount(final Integer accountId, final String name,
        final String path, final boolean isFile) {
        return newBookmark(null, null, name, path, isFile, bkm -> bkm.setAccountId(accountId));
    }

    public static NavResourceBookmark bookmarkByAccount(final Long bookmarkId, final Integer userId,
        final Integer accountId, final String name, final String path, final boolean isFile) {
        return newBookmark(bookmarkId, userId, name, path, isFile, bkm -> bkm.setAccountId(accountId));
    }

    public static NavResourceBookmark bookmarkByAccount(final Long bookmarkId, final Integer userId,
        final Integer accountId, final String name, final String path, final boolean isFile,
        final String deviceIdentifier) {
        return newBookmark(bookmarkId, userId, name, path, isFile, bkm -> {
            bkm.setAccountId(accountId);
            bkm.setDeviceIdentifier(deviceIdentifier);
        });
    }

    public static NavResourceBookmark bookmarkByShare(final Long shareId, final String name, final String path,
        final boolean isFile) {
        return newBookmark(null, null, name, path, isFile, bkm -> bkm.setShareId(shareId));
    }

    public static NavResourceBookmark bookmarkByShare(final Long bookmarkId, final Integer userId,
        final Long shareId, final String name, final String path, final boolean isFile) {
        return newBookmark(bookmarkId, userId, name, path, isFile, bkm -> bkm.setShareId(shareId));
    }

    public static NavResourceBookmark bookmarkByShare(final Long bookmarkId, final Integer userId,
        final Long shareId, final String name, final String path, final boolean isFile,
        final String deviceIdentifier) {

        return newBookmark(bookmarkId, userId, name, path, isFile, bkm -> {
            bkm.setShareId(shareId);
            bkm.setDeviceIdentifier(deviceIdentifier);
        });
    }

    private static NavResourceBookmark newBookmark(final Long bookmarkId, final Integer userId,
        final String name, final String path, final boolean isFile, final Consumer<NavResourceBookmark> updater) {

        final var bookmark = new NavResourceBookmark();
        bookmark.setBookmarkId(bookmarkId);
        bookmark.setUserId(userId);
        bookmark.setName(name);
        bookmark.setPath(path);
        bookmark.setFile(isFile);
        updater.accept(bookmark);
        return bookmark;
    }

    public static void assertBookmark(final NavResourceBookmark expected, final NavResourceBookmark actual) {
        assertNotNull(actual);
        assertNotNull(actual.getBookmarkId());
        if (expected.getBookmarkId() != null) {
            assertEquals(expected.getBookmarkId(), actual.getBookmarkId());
        }
        assertNotNull(actual.getUserId());
        if (expected.getUserId() != null) {
            assertEquals(expected.getUserId(), actual.getUserId());
        }
        if (expected.getAccountId() != null) {
            assertEquals(expected.getAccountId(), actual.getAccountId());
        } else {
            assertEquals(expected.getShareId(), actual.getShareId());
        }
        if (expected.getDeviceIdentifier() != null) {
            assertEquals(expected.getDeviceIdentifier(), actual.getDeviceIdentifier());
        }
        assertEquals(expected.getName(), actual.getName());
        assertEquals(expected.getPath(), actual.getPath());
        assertEquals(expected.isFile(), actual.isFile());
    }

    public static void assertBookmarkList(final List<NavResourceBookmark> expected,
        final List<NavResourceBookmark> actual) {
        assertList(expected, actual, NavResourceBookmark::getBookmarkId, NavResourceTestUtils::assertBookmark);
    }

    // navigation

    public static void assertNavDirectory(final NavDirectory expected, final NavDirectory actual) {
        assertNotNull(actual);
        if (expected.getSubDirs() != null) {
            assertList(expected.getSubDirs(), actual.getSubDirs(), NavDirectory::getName,
                (exp, act) -> {
                    assertNotNull(act);
                    assertEquals(exp.getName(), act.getName());
                });
        } else {
            assertTrue(actual.getSubDirs() == null || actual.getSubDirs().isEmpty());
        }
        if (expected.getFiles() != null) {
            assertList(expected.getFiles(), actual.getFiles(), NavFile::getName,
                (exp, act) -> {
                    assertEquals(exp.getSize(), act.getSize());
                    assertEquals(exp.getModified(), act.getModified());
                });
        } else {
            assertTrue(actual.getFiles() == null || actual.getFiles().isEmpty());
        }
    }

    public static void assertNavDirectory(final NavDirectory template, final NavDirectory actual,
        final String path, final PathRefMapping refMapping) {

        assertNotNull(actual);
        assertEquals(path, actual.getPath());
        refMapping.assertShareId(actual.getShareId(), path);
        refMapping.assertBookmarkId(actual.getBookmarkId(), path);
        if (template.getSubDirs() != null) {
            assertList(template.getSubDirs(), actual.getSubDirs(), NavDirectory::getName,
                (exp, act) -> assertNavDirElement(exp, act, path + '/', refMapping));
        } else {
            assertTrue(actual.getSubDirs() == null || actual.getSubDirs().isEmpty());
        }
        if (template.getFiles() != null) {
            assertList(template.getFiles(), actual.getFiles(), NavFile::getName,
                (exp, act) -> assertNavDirElement(exp, act, path + '/', refMapping));
        } else {
            assertTrue(actual.getFiles() == null || actual.getFiles().isEmpty());
        }
        refMapping.assertAllMapping();
    }

    private static void assertNavDirElement(final NavResource expected, final NavResource actual,
        final String pathPrefix, final PathRefMapping refMapping) {

        assertNotNull(actual);
        final var itemPath = pathPrefix + expected.getName();
        assertEquals(expected.getName(), actual.getName());
        assertEquals(itemPath, actual.getPath());
        if (expected instanceof NavFile expFile) {
            final var actFile = assertInstanceOf(NavFile.class, actual);
            assertTrue(actFile.isFile());
            assertEquals(expFile.getSize(), actFile.getSize());
            assertEquals(expFile.getModified(), actFile.getModified());
        } else {
            assertFalse(actual.isFile());
        }
        refMapping.assertShareId(actual.getShareId(), itemPath);
        refMapping.assertBookmarkId(actual.getBookmarkId(), itemPath);
    }

    public static PathRefMapping emptyPathRefMapping() {
        return new PathRefMapping(Map.of(), Map.of());
    }

    public static PathRefMapping pathRefMapping(final List<NavResourceShare> shares,
        final List<NavResourceBookmark> bookmarks) {
        return pathRefMapping(shares, bookmarks, "");
    }

    public static PathRefMapping pathRefMapping(final List<NavResourceShare> shares,
        final List<NavResourceBookmark> bookmarks, final String prefix) {

        final var cut = prefix == null ? 0 : prefix.length();
        final Function<NavResource, String> pathExtractor =
            cut > 0 ? (NavResource res) -> {
                final var p = res.getPath();
                return p.startsWith(prefix) ? p.substring(cut) : p;
            } : NavResource::getPath;
        final var sharePathMap = shares.stream()
            .collect(Collectors.toMap(pathExtractor, NavResourceShare::getShareId));
        final var bookmarkPathMap = bookmarks.stream()
            .collect(Collectors.toMap(pathExtractor, NavResourceBookmark::getBookmarkId));
        return new PathRefMapping(sharePathMap, bookmarkPathMap);
    }

    public static class PathRefMapping {
        private final Map<String, Long> sharePathMap;
        private final Map<String, Long> bookmarkPathMap;
        private final Set<String> mappedSharePaths = new HashSet<>();
        private final Set<String> mappedBookmarkPaths = new HashSet<>();

        public PathRefMapping(final Map<String, Long> sharePathMap, final Map<String, Long> bookmarkPathMap) {
            this.sharePathMap = sharePathMap;
            this.bookmarkPathMap = bookmarkPathMap;
        }

        void assertShareId(final Long shareId, final String path) {
            final var expected = sharePathMap.get(path);
            if (expected != null) {
                assertEquals(expected, shareId);
                mappedSharePaths.add(path);
            } else {
                assertNull(shareId);
            }
        }

        void assertBookmarkId(final Long bookmarkId, final String path) {
            final var expected = bookmarkPathMap.get(path);
            if (expected != null) {
                assertEquals(expected, bookmarkId, "invalid bookmark for path: " + path);
                mappedBookmarkPaths.add(path);
            } else {
                assertNull(bookmarkId);
            }
        }

        void assertAllMapping() {
            assertEquals(sharePathMap.keySet(), mappedSharePaths);
            assertEquals(bookmarkPathMap.keySet(), mappedBookmarkPaths);
        }
    }

    // utility

    public static <K, V> void assertList(final List<V> expectedList, final List<V> actualList,
        final Function<V, K> keyBuilder, final ValueAsserter<V> asserter) {

        assertNotNull(actualList);
        assertEquals(expectedList.size(), actualList.size());

        final var expectedMap = toMap(expectedList, keyBuilder);
        final var actualMap = toMap(actualList, keyBuilder);
        for (var entry : expectedMap.entrySet()) {
            asserter.assertValue(entry.getValue(), actualMap.get(entry.getKey()));
        }
    }

    public static <K, V> Map<K, V> toMap(final List<V> list, final Function<V, K> keyBuilder) {
        return list.stream().collect(Collectors.toMap(keyBuilder, value -> value));
    }

    @FunctionalInterface
    public interface ValueAsserter<V> {
        void assertValue(V expected, V actual);
    }
}
