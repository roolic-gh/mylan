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
package local.mylan.service.net;

import static java.util.stream.Collectors.toMap;

import com.google.common.annotations.VisibleForTesting;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import local.mylan.common.api.Registration;
import local.mylan.common.utils.ConfUtils;
import local.mylan.service.api.DeviceAccessor;
import local.mylan.service.api.NavResourceService;
import local.mylan.service.api.NavigationService;
import local.mylan.service.api.NotificationService;
import local.mylan.service.api.events.DeviceAccountCrudEvent;
import local.mylan.service.api.events.DeviceCrudEvent;
import local.mylan.service.api.events.DiscoveryDevicesEvent;
import local.mylan.service.api.events.UserAccountResetEvent;
import local.mylan.service.api.events.UserBookmarkCrudEvent;
import local.mylan.service.api.events.UserShareCrudEvent;
import local.mylan.service.api.exceptions.UnauthorizedException;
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
import local.mylan.transport.api.streams.StreamSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class NetworkNavigationService implements NavigationService {
    private static final Logger LOG = LoggerFactory.getLogger(NetworkNavigationService.class);
    private static final Comparator<Device> DEVICE_COMPARATOR = (a, b) ->
        CharSequence.compare(a.getIdentifier(), b.getIdentifier());
    private static final Comparator<DeviceAccount> ACCOUNT_COMPARATOR = (a, b) -> {
        final var byDevice = CharSequence.compare(a.getDeviceIdentifier(), b.getDeviceIdentifier());
        return byDevice == 0 ? CharSequence.compare(a.getUsername(), b.getUsername()) : byDevice;
    };

    private static final String SHORTCUT_FORMAT = "%s%dx%s";
    private static final Pattern SHORTCUT_PATTERN = Pattern.compile("([abs])(\\d+)x(.*)");
    private static final String SHORTCUT_ACCOUNT = "a";
    private static final String SHORTCUT_SHARE = "s";
    private static final String SHORTCUT_BOOKMARK = "b";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final NetworkNavigationServiceConf conf;
    private final Cache<NavKey, NavDirectory> navDirectoryCache;

    private final NavResourceService navResourceService;
    private final Set<String> pendingOnlineDeviceIdentifiers = ConcurrentHashMap.newKeySet();
    private final Map<DeviceProtocol, DeviceAccessor> accessorsMap;
    private final Map<Integer, Device> deviceMap = new ConcurrentHashMap<>();
    private final Map<Integer, DeviceAccountWithCredentials> accountMap = new ConcurrentHashMap<>();
    private final Map<Long, NavResourceShare> shareMap = new ConcurrentHashMap<>();
    private final Map<Long, NavResourceBookmark> bookmarkMap = new ConcurrentHashMap<>();
    private final List<Registration> registrations;

    public NetworkNavigationService(final Path confDir, final NavResourceService navResourceService,
        final NotificationService notificationService, final Collection<? extends DeviceAccessor> accessors) {

        this(navResourceService, notificationService, accessors,
            ConfUtils.loadConfiguration(NetworkNavigationServiceConf.class, confDir));
    }

    @VisibleForTesting
    NetworkNavigationService(final NavResourceService navResourceService, final NotificationService notificationService,
        final Collection<? extends DeviceAccessor> accessors, final NetworkNavigationServiceConf conf) {

        this.navResourceService = navResourceService;
        this.conf = conf;
        accessorsMap = accessors.stream().collect(toMap(DeviceAccessor::protocol, accr -> accr));

        registrations = List.of(
            notificationService.registerEventListener(DiscoveryDevicesEvent.class, this::onDiscovery),
            notificationService.registerEventListener(DeviceCrudEvent.class, this::onDeviceCrud),
            notificationService.registerEventListener(DeviceAccountCrudEvent.class, this::onDeviceAccountCrud),
            notificationService.registerEventListener(UserAccountResetEvent.class, this::onUserAccountReset),
            notificationService.registerEventListener(UserShareCrudEvent.class, this::onUserShareCrud),
            notificationService.registerEventListener(UserBookmarkCrudEvent.class, this::onUserBookmarkCrud)
        );

        navDirectoryCache = CacheBuilder.newBuilder()
            .maximumSize(conf.dirCacheMaxSize())
            .expireAfterWrite(Duration.ofSeconds(conf.dirCacheExpireSeconds()))
            .build();
        loadCaches();
        LOG.info("Initialized.");
    }

    private void loadCaches() {
        navResourceService.getAllDevices().forEach(device -> {
            device.setState(DeviceState.OFFLINE);
            deviceMap.put(device.getDeviceId(), device);
        });

        navResourceService.getAllAccountsWithCredentials().forEach(account -> {
            setRefDetails(account);
            accountMap.put(account.getAccountId(), account);
        });
        // valide unlocked accounts
        executor.submit(() -> accountMap.values().forEach(this::validateUpdateAccountState));

        navResourceService.getAllSharedResources().forEach(share -> {
            setRefDetails(share);
            shareMap.put(share.getShareId(), share);
        });
        navResourceService.getAllBookmarks().forEach(bookmark -> {
            setRefDetails(bookmark);
            bookmarkMap.put(bookmark.getBookmarkId(), bookmark);
        });
    }

    private void setRefDetails(final DeviceAccountWithCredentials account) {
        final var device = deviceMap.get(account.getDeviceId());
        account.setDeviceIdentifier(device == null ? "" : device.getIdentifier());
        account.setState(DeviceAccountState.UNKNOWN);
    }

    private void setRefDetails(final NavResource navResource) {
        if (navResource.getAccountId() != null) {
            // share or bookmark by acount
            final var account = accountMap.get(navResource.getAccountId());
            if (account != null) {
                navResource.setDeviceIdentifier(account.getDeviceIdentifier());
                navResource.setAccountUsername(account.getUsername());
            }
        } else if (navResource.getShareId() != null) {
            // bookmark by share
            final var share = shareMap.get(navResource.getShareId());
            if (share != null) {
                navResource.setDeviceIdentifier(share.getDeviceIdentifier());
                navResource.setShareName(share.getName());
            }
        }
        if (navResource.isFile()) {
            navResource.setFileType(typeFromPath(navResource.getPath()));
        }
    }

    private void onDiscovery(final DiscoveryDevicesEvent event) {
        // update caches first: set online statuses and refresh ip addresses
        pendingOnlineDeviceIdentifiers.clear();
        final var onlineDevicesMap = new HashMap<String, Device>(
            event.devices().stream().collect(toMap(Device::getIdentifier, device -> device)));

        for (var device : deviceMap.values()) {
            final var onlineDevice = onlineDevicesMap.remove(device.getIdentifier());
            if (onlineDevice == null) {
                device.setState(DeviceState.OFFLINE);
            } else {
                device.setIpAddresses(copyIpAddresses(onlineDevice.getIpAddresses()));
                device.setState(DeviceState.ONLINE);
            }
        }

        if (!onlineDevicesMap.isEmpty()) {
            pendingOnlineDeviceIdentifiers.addAll(onlineDevicesMap.keySet());
        }
        // update data layer, causing DeviceCrudEvent with new device id if new device detected
        navResourceService.syncDeviceAddresses(event.devices());
    }

    private void onDeviceCrud(final DeviceCrudEvent event) {
        switch (event.operation()) {
            case CREATE -> {
                final var device = navResourceService.getDevice(event.deviceId());
                device.setState(pendingOnlineDeviceIdentifiers.remove(device.getIdentifier())
                    ? DeviceState.ONLINE : DeviceState.OFFLINE);
                deviceMap.put(device.getDeviceId(), device);
            }
            case DELETE -> {
                deviceMap.remove(event.deviceId());
                onDeviceRemoved(event.deviceId());
            }
        }
    }

    private void onDeviceRemoved(final Integer deviceId) {
        for (var it = accountMap.entrySet().iterator(); it.hasNext(); ) {
            final var entry = it.next();
            if (Objects.equals(entry.getValue().getDeviceId(), deviceId)) {
                it.remove();
                onAccountRemoved(entry.getKey());
            }
        }
    }

    @Override
    public List<Device> listDevices() {
        return deviceMap.values().stream()
            .filter(device -> device.getProtocol() != DeviceProtocol.LOCAL)
            .map(NetworkNavigationService::copyDevice).sorted(DEVICE_COMPARATOR).toList();
    }

    private static Device copyDevice(final Device device) {
        final var copy = new Device(device.getIdentifier(), device.getProtocol());
        copy.setDeviceId(device.getDeviceId());
        copy.setState(device.getState());
        copy.setIpAddresses(copyIpAddresses(device.getIpAddresses()));
        return copy;
    }

    private static List<DeviceIpAddress> copyIpAddresses(final List<DeviceIpAddress> ipAddresses) {
        return ipAddresses == null
            ? List.of() : ipAddresses.stream().map(ipa -> new DeviceIpAddress(ipa.getIpAddress())).toList();
    }

    @Override
    public List<DeviceAccount> listUserDeviceAccounts(final Integer userId) {
        return accountMap.values().stream().filter(account -> Objects.equals(userId, account.getUserId()))
            .map(NetworkNavigationService::copyAccount).sorted(ACCOUNT_COMPARATOR).toList();
    }

    private static DeviceAccount copyAccount(final DeviceAccountWithCredentials account) {
        final var copy = new DeviceAccount();
        copy.setAccountId(account.getAccountId());
        copy.setDeviceId(account.getDeviceId());
        copy.setDeviceIdentifier(account.getDeviceIdentifier());
        copy.setUserId(account.getUserId());
        copy.setUsername(account.getUsername());
        copy.setState(account.getState());
        copy.setLockState(account.getLockState());
        return copy;
    }

    private static DeviceAccount copyAccount(final DeviceAccount account) {
        final var copy = new DeviceAccount();
        copy.setAccountId(account.getAccountId());
        copy.setDeviceId(account.getDeviceId());
        copy.setUserId(account.getUserId());
        copy.setUsername(account.getUsername());
        copy.setState(account.getState());
        return copy;
    }

    @Override
    public DeviceAccount unlockAccount(final Integer userId, final Integer accountId, final String key) {
        final var account = validAccount(accountId, userId);
        if (account.getLockState() == DeviceAccountLockState.LOCKED) {
            account.unlock(key);
            if (account.getLockState() == DeviceAccountLockState.UNLOCKED) {
                validateUpdateAccountState(account);
            }
        }
        return copyAccount(account);
    }

    @Override
    public DeviceAccount lockAccount(final Integer userId, final Integer accountId) {
        final var account = validAccount(accountId, userId);
        if (account.getLockState() == DeviceAccountLockState.UNLOCKED) {
            account.lock();
        }
        return copyAccount(account);
    }

    private void onUserAccountReset(final UserAccountResetEvent event) {
        final var userId = event.userId();
        accountMap.values().stream()
            .filter(account -> Objects.equals(account.getUserId(), userId))
            .forEach(account -> {
                account.reset();
                account.setState(DeviceAccountState.INVALID);
            });
    }

    private void onDeviceAccountCrud(final DeviceAccountCrudEvent event) {
        final var accountId = event.accountId();
        switch (event.operation()) {
            case CREATE, UPDATE -> {
                final var account = navResourceService.getAccountWithCredentials(accountId);
                setRefDetails(account);
                account.setState(DeviceAccountState.UNKNOWN);
                validateUpdateAccountState(account);
                accountMap.put(accountId, account);
            }
            case DELETE -> {
                accountMap.remove(accountId);
                onAccountRemoved(accountId);
            }
        }
    }

    private void onAccountRemoved(final Integer accountId) {
        for (var it = shareMap.entrySet().iterator(); it.hasNext(); ) {
            final var entry = it.next();
            if (Objects.equals(entry.getValue().getAccountId(), accountId)) {
                it.remove();
                onShareRemoved(entry.getKey());
            }
        }
        bookmarkMap.entrySet().removeIf(entry -> Objects.equals(entry.getValue().getAccountId(), accountId));
    }

    private void validateUpdateAccountState(final DeviceAccountWithCredentials account) {
        if (account.getLockState() == DeviceAccountLockState.LOCKED) {
            return;
        }
        final var device = deviceMap.get(account.getDeviceId());
        final var accessor = device == null ? null : accessorsMap.get(device.getProtocol());
        if (accessor == null) {
            return;
        }
        try {
            account.setState(accessor.validateCredentials(device, account));
        } catch (Exception e) {
            // ignore
        }
    }

    @Override
    public DeviceAccount validateAccount(final DeviceAccount account) {
        final var device = validDevice(account.getDeviceId());
        final var accessor = validAccessor(device.getProtocol());
        final var state = accessor.validateCredentials(device, account);
        final var result = copyAccount(account);
        result.setState(state);
        return result;
    }

    private Set<Integer> userAccountIds(final Integer userId) {
        return accountMap.entrySet().stream()
            .filter(entry -> Objects.equals(entry.getValue().getUserId(), userId))
            .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    @Override
    public NavResourceShare getUserShare(final Integer userId, final Long shareId) {
        final var share = validShare(shareId);
        final var account = validAccount(share.getAccountId(), userId);
        return copyShare(share, Set.of(account.getAccountId()));
    }

    @Override
    public List<NavResourceShare> listShares(final Integer userId) {
        final var userAccountIds = userAccountIds(userId);
        if (userId == null) {
            return shareMap.values().stream()
                .filter(share -> share.getShareType() == ShareType.ALL)
                .map(share -> copyShare(share, Set.of()))
                .toList();
        }
        return shareMap.values().stream()
            .filter(share -> userAccountIds.contains(share.getAccountId()) ||
                share.getShareType() == ShareType.ALL
                || share.getShareType() == ShareType.REGISTERED)
            .map(share -> copyShare(share, userAccountIds))
            .toList();
    }

    @Override
    public List<NavResourceShare> listUserShares(final Integer userId) {
        if (userId == null) {
            return List.of();
        }
        final var userAccountIds = userAccountIds(userId);
        return shareMap.values().stream()
            .filter(share -> userAccountIds.contains(share.getAccountId()))
            .map(share -> copyShare(share, userAccountIds))
            .toList();
    }

    private static NavResourceShare copyShare(final NavResourceShare share, final Set<Integer> userAccountIds) {
        final var copy = new NavResourceShare();
        copy.setShareId(share.getShareId());
        copy.setDeviceIdentifier(share.getDeviceIdentifier());
        copy.setName(share.getName());
        copy.setFile(share.isFile());
        copy.setFileType(share.getFileType());
        if (userAccountIds.contains(share.getAccountId())) {
            // available to owner only
            copy.setAccountId(share.getAccountId());
            copy.setAccountUsername(share.getAccountUsername());
            copy.setPath(share.getPath());
            copy.setShareType(share.getShareType());
        }
        return copy;
    }

    private void onUserShareCrud(final UserShareCrudEvent event) {
        final var shareId = event.id();
        switch (event.operation()) {
            case CREATE, UPDATE -> {
                final var share = event.share();
                setRefDetails(share);
                shareMap.put(shareId, share);
            }
            case DELETE -> {
                shareMap.remove(shareId);
                onShareRemoved(shareId);
            }
        }
    }

    private void onShareRemoved(final Long shareId) {
        bookmarkMap.entrySet().removeIf(entry -> Objects.equals(entry.getValue().getShareId(), shareId));
    }

    @Override
    public NavResourceBookmark getUserBookmark(final Integer userId, final Long bookmarkId) {
        return copyBookmark(validBookmark(bookmarkId, userId));
    }

    @Override
    public List<NavResourceBookmark> listUserBookmarks(final Integer userId) {
        return bookmarkMap.values().stream()
            .filter(bookmark -> Objects.equals(bookmark.getUserId(), userId))
            .map(NetworkNavigationService::copyBookmark).toList();
    }

    private static NavResourceBookmark copyBookmark(final NavResourceBookmark bookmark) {
        final var copy = new NavResourceBookmark();
        copy.setBookmarkId(bookmark.getBookmarkId());
        copy.setUserId(bookmark.getUserId());
        copy.setName(bookmark.getName());
        copy.setDeviceIdentifier(bookmark.getDeviceIdentifier());
        copy.setFile(bookmark.isFile());
        copy.setFileType(bookmark.getFileType());
        copy.setAccountId(bookmark.getAccountId());
        copy.setAccountUsername(bookmark.getAccountUsername());
        copy.setShareId(bookmark.getShareId());
        copy.setShareName(bookmark.getShareName());
        copy.setPath(bookmark.getPath());
        return copy;
    }

    private void onUserBookmarkCrud(final UserBookmarkCrudEvent event) {
        final var bookmarkId = event.id();
        switch (event.operation()) {
            case CREATE, UPDATE -> {
                final var bookmark = event.bookmark();
                setRefDetails(bookmark);
                bookmarkMap.put(bookmarkId, bookmark);
            }
            case DELETE -> bookmarkMap.remove(bookmarkId);
        }
    }

    @Override
    public NavDirectory readDeviceDirectoryByAccount(final Integer userId, final Integer accountId,
        final String path) {

        final var account = validAccount(accountId, userId);
        final var dir = readDirectory(getPointer(account, path));
        dir.setAccount(copyAccount(account));
        setDirPathsAndRefs(dir, path, sharePathMap(accountId, path, null), bookmarkPathMap(accountId, path, null));
        return dir;
    }

    @Override
    public NavDirectory readDeviceDirectoryByShare(final Integer userId, final Long shareId, final String path) {
        final var share = ensureIsDir(validShare(shareId));
        final var account = validAccount(share.getAccountId());
        final var dir = readDirectory(getPointer(share, userId, path));
        dir.setTopResource(copyShare(share,
            userId != null && Objects.equals(account.getUserId(), userId) ? Set.of(account.getAccountId()) : Set.of()
        ));
        setDirPathsAndRefs(dir, path, Map.of(), bookmarkPathMap(shareId, userId, path, null));
        return dir;
    }

    @Override
    public NavDirectory readDeviceDirectoryByBookmark(final Integer userId, final Long bookmarkId, final String path) {
        final var bookmark = ensureIsDir(validBookmark(bookmarkId, userId));
        final var accountId = bookmark.getAccountId();
        final var byAccount = accountId != null;
        final var shareId = bookmark.getShareId();
        final var pathPrefix = bookmark.getPath();
        final var dir = readDirectory(getPointer(bookmark, userId, path));
        dir.setTopResource(copyBookmark(bookmark));
        setDirPathsAndRefs(dir, path,
            byAccount ? sharePathMap(accountId, path, bookmark.getPath()) : Map.of(),
            byAccount ? bookmarkPathMap(accountId, path, pathPrefix)
                : bookmarkPathMap(shareId, userId, path, pathPrefix));
        return dir;
    }

    private NavPointer getPointer(final DeviceAccountWithCredentials account, final String path) {
        return new NavPointer(validDevice(account.getDeviceId()), account, validPath(path));
    }

    private NavPointer getPointer(final NavResourceShare share, final Integer userId, final String path) {
        return getPointer(validAccount(share, userId), joinPaths(share.getPath(), path));
    }

    private NavPointer getPointer(final NavResourceBookmark bookmark, final Integer userId, final String path) {
        final String subPath = joinPaths(bookmark.getPath(), path);
        if (bookmark.getAccountId() != null) {
            final var account = validAccount(bookmark.getAccountId(), userId);
            return getPointer(account, subPath);
        }
        final var share = validShare(bookmark.getShareId());
        return getPointer(share, userId, subPath);
    }

    private static <T extends NavResource> T ensureIsDir(final T resource) {
        if (resource.isFile()) {
            throw new IllegalArgumentException("Requested resource is not a directory");
        }
        return resource;
    }

    private NavDirectory readDirectory(final NavPointer pointer) {
        ensureUnlocked(pointer.account);
        final var accessor = validAccessor(pointer.device.getProtocol());
        if (conf.dirCacheEnabled()) {
            final var key = new NavKey(pointer.account.getAccountId(), pointer.path);
            try {
                return copyDirectory(navDirectoryCache.get(key,
                    () -> accessor.listDirectory(pointer.device, pointer.account, pointer.path)));
            } catch (ExecutionException e) {
                throw new IllegalStateException(e);
            }
        }
        return accessor.listDirectory(pointer.device, pointer.account, pointer.path);
    }

    private static NavDirectory copyDirectory(final NavDirectory dir) {
        final var subdirs = dir.getSubDirs() == null ? null :
            dir.getSubDirs().stream().map(sd -> new NavDirectory(sd.getName())).toList();
        final var files = dir.getFiles() == null ? null :
            dir.getFiles().stream().map(fl -> new NavFile(fl.getName(), fl.getSize(), fl.getModified())).toList();
        return new NavDirectory(subdirs, files);
    }

    @Override
    public String createShortcutByAccount(final Integer accountId, final String path) {
        return SHORTCUT_FORMAT.formatted(SHORTCUT_ACCOUNT, accountId, validPath(path));
    }

    @Override
    public String createShortcutByShare(final Long shareId, final String path) {
        return SHORTCUT_FORMAT.formatted(SHORTCUT_SHARE, shareId, validPath(path));
    }

    @Override
    public String createShortcutByBookmark(final Long bookmarkId, final String path) {
        return SHORTCUT_FORMAT.formatted(SHORTCUT_BOOKMARK, bookmarkId, validPath(path));
    }

    @Override
    public StreamSource getStreamSource(final String shortcut, final Integer userId) {
        final var matcher = SHORTCUT_PATTERN.matcher(shortcut);
        if (matcher.matches()) {
            final var digits = matcher.group(2);
            final var path = matcher.group(3);
            switch (matcher.group(1)) {
                case "a" -> {
                    final var account = validAccount(Integer.parseInt(digits), userId);
                    return getStreamSource(getPointer(account, path));
                }
                case "s" -> {
                    final var share = validShare(Long.parseLong(digits));
                    return getStreamSource(getPointer(share, userId, path));
                }
                case "b" -> {
                    final var bookmark = validBookmark(Long.parseLong(digits), userId);
                    return getStreamSource(getPointer(bookmark, userId, path));
                }
                default -> {
                }
            }
        }
        throw new IllegalArgumentException("Invalid shortcut");
    }

    private StreamSource getStreamSource(final NavPointer pointer) {
        final var accessor = validAccessor(pointer.device().getProtocol());
        return accessor.getStreamSource(pointer.device(), pointer.account(), pointer.path());
    }

    @Override
    public void stop() {
        executor.shutdown();
        registrations.forEach(Registration::terminate);
        accessorsMap.values().forEach(DeviceAccessor::stop);
        navDirectoryCache.cleanUp();
        LOG.info("Stopped.");
    }

    private Device validDevice(final Integer deviceId) {
        final var device = deviceId == null ? null : deviceMap.get(deviceId);
        if (device == null) {
            throw new IllegalArgumentException("Invalid device ID %s.".formatted(deviceId));
        }
        return device;
    }

    private DeviceAccessor validAccessor(final DeviceProtocol protocol) {
        final var accessor = accessorsMap.get(protocol);
        if (accessor == null) {
            throw new IllegalStateException("Unsupported protocol %s.".formatted(protocol));
        }
        return accessor;
    }

    private DeviceAccountWithCredentials validAccount(final Integer accountId) {
        final var account = accountMap.get(accountId);
        if (account == null) {
            throw new IllegalArgumentException("Device account with id % does not exist.".formatted(accountId));
        }
        return account;
    }

    private DeviceAccountWithCredentials validAccount(final Integer accountId, final Integer userId) {
        final var account = validAccount(accountId);
        if (!Objects.equals(userId, account.getUserId())) {
            throw new UnauthorizedException("Only account owner can interact with the account.");
        }
        return account;
    }

    private DeviceAccountWithCredentials validAccount(final NavResourceShare share, final Integer userId) {
        final var account = validAccount(share.getAccountId());
        if (share.getShareType() == ShareType.ALL
            || userId != null && share.getShareType() == ShareType.REGISTERED
            || Objects.equals(userId, account.getUserId())) {
            return account;
        }
        throw new UnauthorizedException("Shared resource is not eligible to access.");
    }

    private static DeviceAccountWithCredentials ensureUnlocked(final DeviceAccountWithCredentials account) {
        if (account.getLockState() == DeviceAccountLockState.LOCKED) {
            throw new IllegalStateException("Account is locked.");
        }
        return account;
    }

    private NavResourceShare validShare(final Long shareId) {
        final var share = shareMap.get(shareId);
        if (share == null) {
            throw new IllegalArgumentException("Shared resource with id % does not exist.".formatted(shareId));
        }
        return share;
    }

    private NavResourceBookmark validBookmark(final Long bookmarkId, final Integer userId) {
        final var bookmark = bookmarkMap.get(bookmarkId);
        if (bookmark == null || !Objects.equals(userId, bookmark.getUserId())) {
            // threat other user's bookmarks as non-existent
            throw new IllegalArgumentException("Bookmark with id % does not exist.".formatted(bookmarkId));
        }
        return bookmark;
    }

    private static String rootedPath(final String path) {
        final var vp = validPath(path);
        return vp.isEmpty() || vp.startsWith("/") ? vp : '/' + vp;

    }

    private static String joinPaths(final String parent, final String child) {
        final var parentPath = validPath(parent);
        final var childPath = validPath(child);
        if (parentPath.isEmpty()) {
            return childPath;
        }
        if (childPath.isEmpty()) {
            return parentPath;
        }
        return Path.of(parentPath)
            .resolve(childPath.startsWith("/") ? childPath.substring(1) : childPath).toString();
    }

    private static String validPath(final String path) {
        return path == null || path.isEmpty() || "/".equals(path) ? "" : path;
    }

    private Map<String, Long> sharePathMap(final Integer accountId, final String path, final String prefix) {
        final var filtered = shareMap.values().stream()
            .filter(share -> Objects.equals(share.getAccountId(), accountId)).toList();
        return resourcePathToIdMap(filtered, path, prefix, NavResource::getShareId);
    }

    private Map<String, Long> bookmarkPathMap(final Integer accountId, final String path, final String prefix) {
        final var filtered = bookmarkMap.values().stream()
            .filter(bkm -> Objects.equals(bkm.getAccountId(), accountId)).toList();
        return resourcePathToIdMap(filtered, path, prefix, NavResource::getBookmarkId);
    }

    private Map<String, Long> bookmarkPathMap(final Long shareId, final Integer userId, final String path,
        final String prefix) {

        if (userId == null) {
            return Map.of();
        }
        final var filtered = bookmarkMap.values().stream()
            .filter(bkm -> Objects.equals(bkm.getShareId(), shareId) && Objects.equals(bkm.getUserId(), userId))
            .toList();
        return resourcePathToIdMap(filtered, path, prefix, NavResource::getBookmarkId);
    }

    private static <T extends NavResource> Map<String, Long> resourcePathToIdMap(final Collection<T> resources,
        final String path, final String prefix, final Function<T, Long> idExtractor) {

        if (resources.isEmpty()) {
            return Map.of();
        }
        final var searchPath = rootedPath(joinPaths(prefix, path));
        final var cut = prefix == null ? 0 : rootedPath(prefix).length();
        return resources.stream()
            .filter(res -> searchPath.isEmpty() || res.getPath().startsWith(searchPath))
            .collect(toMap(res -> {
                final var p = res.getPath();
                return cut > 0 ? p.substring(cut) : p;
            }, idExtractor));
    }

    private static void setDirPathsAndRefs(final NavDirectory dir, final String path, final Map<String, Long> shareMap,
        final Map<String, Long> bookmarkMap) {

        final var dirPath = rootedPath(path);
        setPathAndRefs(dir, dirPath, shareMap, bookmarkMap);
        final var pathPrefix = dirPath + '/';
        if (dir.getSubDirs() != null) {
            dir.getSubDirs().forEach(sd -> setPathAndRefs(sd, pathPrefix + sd.getName(), shareMap, bookmarkMap));
        }
        if (dir.getFiles() != null) {
            dir.getFiles().forEach(file -> setPathAndRefs(file, pathPrefix + file.getName(), shareMap, bookmarkMap));
        }
    }

    private static void setPathAndRefs(final NavResource res, final String path, final Map<String, Long> shareMap,
        final Map<String, Long> bookmarkMap) {

        res.setPath(path);
        res.setShareId(shareMap.get(path));
        res.setBookmarkId(bookmarkMap.get(path));
        if (res.isFile()) {
            res.setFileType(typeFromPath(res.getPath()));
        }
    }

    private static String typeFromPath(final String path) {
        final var cut = path == null ? -1 : path.lastIndexOf('.') + 1;
        return cut > 0 && cut < path.length() ? path.substring(cut).toLowerCase(Locale.ENGLISH) : null;
    }

    private record NavKey(Integer accountId, String path) {
    }

    private record NavPointer(Device device, DeviceAccountWithCredentials account, String path) {
    }
}
