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
package local.mylan.service.data;

import static com.google.common.base.Preconditions.checkArgument;
import static java.util.Objects.requireNonNull;
import static java.util.stream.Collectors.toMap;
import static java.util.stream.Collectors.toSet;

import com.google.common.annotations.VisibleForTesting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import local.mylan.service.api.EncryptionService;
import local.mylan.service.api.NavResourceService;
import local.mylan.service.api.NotificationService;
import local.mylan.service.api.events.CrudOperation;
import local.mylan.service.api.events.DeviceAccountCrudEvent;
import local.mylan.service.api.events.DeviceCrudEvent;
import local.mylan.service.api.events.UserAccountResetEvent;
import local.mylan.service.api.events.UserBookmarkCrudEvent;
import local.mylan.service.api.events.UserShareCrudEvent;
import local.mylan.service.api.exceptions.DataCollisionException;
import local.mylan.service.api.exceptions.UnauthorizedException;
import local.mylan.service.api.model.Device;
import local.mylan.service.api.model.DeviceAccount;
import local.mylan.service.api.model.DeviceAccountWithCredentials;
import local.mylan.service.api.model.DeviceIpAddress;
import local.mylan.service.api.model.DeviceProtocol;
import local.mylan.service.api.model.NavResourceBookmark;
import local.mylan.service.api.model.NavResourceShare;
import local.mylan.service.data.entities.DeviceAccountEntity;
import local.mylan.service.data.entities.DeviceEntity;
import local.mylan.service.data.entities.DeviceIpAddressEntity;
import local.mylan.service.data.entities.NavResourceBookmarkEntity;
import local.mylan.service.data.entities.NavResourceShareEntity;
import local.mylan.service.data.entities.Queries;
import local.mylan.service.data.entities.UserEntity;
import local.mylan.service.data.mappers.NavResourceModelMapper;
import local.mylan.service.spi.model.EncryptedDeviceAccountWithCredentials;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.exception.ConstraintViolationException;
import org.mapstruct.factory.Mappers;

public class NavResourceDataService extends AbstractDataService implements NavResourceService {
    private static final NavResourceModelMapper MAPPER = Mappers.getMapper(NavResourceModelMapper.class);

    @VisibleForTesting
    static final String LOCAL_DEVICE_IDENTIFIER = "MyLAN.local";
    @VisibleForTesting
    static final String LOCAL_ACCOUNT_USERNAME = "local";
    private static final String LOCKED_INDICATOR = "LCK";

    private final EncryptedDeviceAccountWithCredentials.Encryptor encryptor;
    private final EncryptedDeviceAccountWithCredentials.Decryptor decryptor;
    private final NotificationService notificationService;

    @VisibleForTesting
    final Integer localDeviceId;
    @VisibleForTesting
    final Integer localAccountId;

    public NavResourceDataService(final SessionFactory sessionFactory, final EncryptionService encryptionService,
        final NotificationService notificationService) {

        super(sessionFactory);
        this.notificationService = notificationService;

        encryptor = (value, key) -> key == null ? encryptionService.encrypt(value)
            : encryptionService.encrypt(value, key);
        decryptor = (value, key) -> key == null ? encryptionService.decrypt(value)
            : encryptionService.decrypt(value, key);

        final var localDevice = getLocalDeviceEntity();
        localDeviceId = localDevice.getDeviceId();
        final var localAccount = getLocalAccountEntity(localDevice);
        localAccountId = localAccount.getAccountId();
    }

    @Override
    public void syncLocalDevice(final String localDeviceIdentifier) {
        requireNonNull(localDeviceIdentifier);
        checkArgument(!localDeviceIdentifier.isEmpty(), "Local device identifier should not be empty");
        final var entity = getLocalDeviceEntity();
        if (!localDeviceIdentifier.equals(entity.getIdentifier())) {
            entity.setIdentifier(localDeviceIdentifier);
            inTransaction(session -> session.merge(entity));
        }
    }

    private DeviceEntity getLocalDeviceEntity() {
        return fromTransaction(session -> {
            final var curLocalDevice =
                session.createNamedQuery(Queries.GET_LOCAL_DEVICE, DeviceEntity.class).uniqueResult();
            if (curLocalDevice != null) {
                return curLocalDevice;
            }
            final var newLocalDevice = new DeviceEntity();
            newLocalDevice.setIdentifier(LOCAL_DEVICE_IDENTIFIER);
            newLocalDevice.setProtocol(DeviceProtocol.LOCAL);
            session.persist(newLocalDevice);
            return newLocalDevice;
        });
    }

    @Override
    public void syncLocalAccount(final String localAccountUsername) {
        requireNonNull(localAccountUsername);
        checkArgument(!localAccountUsername.isEmpty(), "Local account username should not be empty");
        final var entity = getLocalAccountEntity(null);
        if (!localAccountUsername.equals(entity.getUsername())) {
            entity.setUsername(localAccountUsername);
            inTransaction(session -> session.merge(entity));
        }

    }

    private DeviceAccountEntity getLocalAccountEntity(final DeviceEntity localDevice) {
        return fromTransaction(session -> {
            final var curLocalAccount =
                session.createNamedQuery(Queries.GET_LOCAL_ACCOUNT, DeviceAccountEntity.class).uniqueResult();
            if (curLocalAccount != null) {
                return curLocalAccount;
            }
            requireNonNull(localDevice);
            final var newLocalAccount = new DeviceAccountEntity();
            newLocalAccount.setDevice(localDevice);
            newLocalAccount.setUsername(LOCAL_ACCOUNT_USERNAME);
            session.persist(newLocalAccount);
            return newLocalAccount;
        });
    }

    @Override
    public Device getDevice(final Integer deviceId) {
        return entityById(DeviceEntity.class, deviceId).map(MAPPER::fromEntity).orElse(null);
    }

    @Override
    public List<Device> getAllDevices() {
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_DEVICES, DeviceEntity.class).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public Device createDevice(final Device device) {
        requireNonNull(device);
        checkArgument(device.getProtocol() != null && device.getProtocol() != DeviceProtocol.LOCAL,
            "illegal device protocol");
        final var entity = MAPPER.toEntity(device);
        if (entity.getIpAddresses() != null) {
            entity.getIpAddresses().forEach(ip -> ip.setDevice(entity));
        }
        try {
            inTransaction(session -> session.persist(entity));
            notificationService.raiseEvent(new DeviceCrudEvent(entity.getDeviceId(), CrudOperation.CREATE));
        } catch (ConstraintViolationException e) {
            throw new DataCollisionException("Device with identifier %s already exists."
                .formatted(device.getIdentifier()), e);
        }
        return MAPPER.fromEntity(entity);
    }

    @Override
    public void removeDevice(final Integer deviceId) {
        requireNonNull(deviceId, "deviceId is required");
        checkArgument(!deviceId.equals(localDeviceId),
            "Requested device is for internal use only. It cannot be deleted");
        boolean removed = fromTransaction(session -> {
            final var entity = session.get(DeviceEntity.class, deviceId);
            if (entity != null) {
                session.remove(entity);
                return true;
            }
            return false;
        });
        if (removed) {
            notificationService.raiseEvent(new DeviceCrudEvent(deviceId, CrudOperation.DELETE));
        }
    }

    @Override
    public void addDeviceAddress(final Integer deviceId, final DeviceIpAddress ipAddress) {
        final var deviceEntity = validDeviceEntity(deviceId);
        if (deviceEntity.getIpAddresses() != null) {
            for (var deviceIp : deviceEntity.getIpAddresses()) {
                if (deviceIp.getIpAddress().equals(ipAddress.getIpAddress())) {
                    // ip address already assigned to device. ignore
                    return;
                }
            }
        }
        final var addressEntity = MAPPER.toEntity(ipAddress);
        addressEntity.setDevice(deviceEntity);
        try {
            inTransaction(session -> session.persist(addressEntity));
        } catch (ConstraintViolationException e) {
            throw new DataCollisionException("IP Address %s is already assigned."
                .formatted(ipAddress.getIpAddress()), e);
        }
    }

    @Override
    public void removeDeviceAddress(final Integer deviceId, final String ipAddress) {
        final var entity = fromSession(session -> session.get(DeviceIpAddressEntity.class, ipAddress));
        if (entity == null) {
            return; // already absent
        }
        if (!Objects.equals(deviceId, entity.getDeviceId())) {
            throw new DataCollisionException("IP Address %s does not belong to device with id %d"
                .formatted(ipAddress, deviceId));
        }
        inTransaction(session -> session.remove(entity));
    }

    @Override
    public void syncDeviceAddresses(final List<Device> devices) {
        if (devices == null || devices.isEmpty()) {
            return;
        }
        // synchronize device-to-ip-address mapping
        final var checkedAddresses = devices.stream()
            .filter(device -> device.getIpAddresses() != null)
            .flatMap(device -> device.getIpAddresses().stream())
            .map(DeviceIpAddress::getIpAddress).collect(toSet());

        final var deviceEntities = fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_DEVICES, DeviceEntity.class).getResultList());
        final var deviceEntityMap = deviceEntities.stream()
            .collect(toMap(DeviceEntity::getIdentifier, entity -> entity));
        final var allIpAddressMap = deviceEntities.stream()
            .filter(entity -> entity.getIpAddresses() != null)
            .flatMap(entity -> entity.getIpAddresses().stream())
            .collect(toMap(DeviceIpAddressEntity::getIpAddress, entity -> entity));

        final var newEntities = fromTransaction(session -> {
            final var newDevices = new ArrayList<DeviceEntity>();
            for (var device : devices) {
                if (device.getIpAddresses() == null) {
                    continue;
                }
                final var deviceEntity = deviceEntityMap.get(device.getIdentifier());
                if (deviceEntity != null) {
                    final var ipAddressEntityMap = new HashMap<String, DeviceIpAddressEntity>(
                        deviceEntity.getIpAddresses() == null ? Map.of() : deviceEntity.getIpAddresses().stream()
                            .collect(toMap(DeviceIpAddressEntity::getIpAddress, entity -> entity)));

                    for (var ipAddress : device.getIpAddresses()) {
                        if (ipAddressEntityMap.remove(ipAddress.getIpAddress()) == null) {
                            // reassign device if assigned to other device, otherwise create new entry
                            updateOrInsertIpAddress(session, deviceEntity,
                                allIpAddressMap.get(ipAddress.getIpAddress()), ipAddress);
                        }
                    }
                    // invalid ip addresses to remove
                    for (var ipAddressEntity : ipAddressEntityMap.values()) {
                        // if only it's not assigned to other device within current sync list
                        // (those to be updated not removed)
                        if (!checkedAddresses.contains(ipAddressEntity.getIpAddress())) {
                            session.remove(ipAddressEntity);
                        }
                    }
                } else {
                    // new device
                    final var newDeviceEntity = MAPPER.toEntity(device);
                    newDeviceEntity.setIpAddresses(List.of());
                    session.persist(newDeviceEntity);
                    newDevices.add(newDeviceEntity);
                    for (var ipAddress : device.getIpAddresses()) {
                        updateOrInsertIpAddress(session, newDeviceEntity,
                            allIpAddressMap.get(ipAddress.getIpAddress()), ipAddress);
                    }
                }
            }
            return newDevices;
        });
        // notify new devices registered
        newEntities.forEach(entity ->
            notificationService.raiseEvent(new DeviceCrudEvent(entity.getDeviceId(), CrudOperation.CREATE)));
    }

    private static void updateOrInsertIpAddress(final Session session, final DeviceEntity deviceEntity,
        final DeviceIpAddressEntity ipAddressEntity, final DeviceIpAddress ipAddress) {

        if (ipAddressEntity != null) {
            ipAddressEntity.setDevice(deviceEntity);
            session.merge(ipAddressEntity);
        } else {
            final var newEntity = MAPPER.toEntity(ipAddress);
            newEntity.setDevice(deviceEntity);
            session.persist(newEntity);
        }
    }

    @Override
    public DeviceAccount getAccount(final Integer accountId) {
        return entityById(DeviceAccountEntity.class, accountId).map(MAPPER::fromEntity).orElse(null);
    }

    @Override
    public DeviceAccountWithCredentials getAccountWithCredentials(final Integer accountId) {
        return entityById(DeviceAccountEntity.class, accountId)
            .map(this::toDeviceAccountWithCredentials).orElse(null);
    }

    private DeviceAccountWithCredentials toDeviceAccountWithCredentials(final DeviceAccountEntity entity) {
        final var acc = new EncryptedDeviceAccountWithCredentials(encryptor, decryptor,
            LOCKED_INDICATOR.equals(entity.getKey()));
        acc.setAccountId(entity.getAccountId());
        acc.setUserId(entity.getUserId());
        acc.setDeviceId(entity.getDeviceId());
        acc.setUsername(entity.getUsername());
        acc.setPassword(entity.getPassword());
        return acc;
    }

    @Override
    public List<DeviceAccount> getAllAccounts() {
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_ACCOUNTS, DeviceAccountEntity.class).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public List<DeviceAccountWithCredentials> getAllAccountsWithCredentials() {
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_ACCOUNTS, DeviceAccountEntity.class).getResultList()
        ).stream().map(this::toDeviceAccountWithCredentials).toList();
    }

    @Override
    public List<DeviceAccount> getUserAccounts(final Integer userId) {
        requireNonNull(userId);
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_USER_ACCOUNTS, DeviceAccountEntity.class)
                .setParameter("userId", userId).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public DeviceAccount createAccount(final Integer userId, final DeviceAccount account) {
        requireNonNull(account, "account data is requred");
        final var deviceEntity = validDeviceEntity(account.getDeviceId());
        final var userEntity = validUserEntity(userId);
        final var entity = MAPPER.toEntity(account);
        entity.setDevice(deviceEntity);
        entity.setUser(userEntity);
        // direct setting foreign key ids allows skipping post-persitence refresh to ensure the entity is up-to-date
        entity.setDeviceId(deviceEntity.getDeviceId());
        entity.setUserId(userEntity.getUserId());
        // encrypt password
        encryptPassword(entity, account);
        try {
            inTransaction(session -> session.persist(entity));
            notificationService.raiseEvent(new DeviceAccountCrudEvent(entity.getAccountId(), CrudOperation.CREATE));
            return MAPPER.fromEntity(entity);
        } catch (ConstraintViolationException e) {
            throw new DataCollisionException("Account for user %s at device %s is already defined."
                .formatted(account.getUsername(), deviceEntity.getIdentifier()), e);
        }
    }

    private void encryptPassword(final DeviceAccountEntity entity, final DeviceAccount account) {
        final var key = Optional.ofNullable(account.getKey()).orElse("");
        entity.setPassword(encryptor.encrypt(account.getPassword(), key.isEmpty() ? null : key));
        entity.setKey(key.isEmpty() ? null : LOCKED_INDICATOR);
    }

    @Override
    public DeviceAccount updateAccount(final Integer userId, final DeviceAccount account) {
        final var entity = validAccountEntity(account.getAccountId());
        validateOwner(userId, entity.getUserId(), "Account can be updated by owner only");
        entity.setUsername(account.getUsername());
        encryptPassword(entity, account);
        inTransaction(session -> session.merge(entity));
        notificationService.raiseEvent(new DeviceAccountCrudEvent(account.getAccountId(), CrudOperation.UPDATE));
        return MAPPER.fromEntity(entity);
    }

    @Override
    public void removeAccount(final Integer userId, final Integer accountId) {
        requireNonNull(accountId, "accountId is required");
        checkArgument(!accountId.equals(localAccountId),
            "Requested account is for internal use only. It cannot be deleted");
        boolean removed = fromTransaction(session -> {
            final var entity = session.get(DeviceAccountEntity.class, accountId);
            if (entity != null) {
                validateOwner(userId, entity.getUserId(), "Account can be removed by owner only");
                session.remove(entity);
                return true;
            }
            return false;
        });
        if (removed) {
            notificationService.raiseEvent(new DeviceAccountCrudEvent(accountId, CrudOperation.DELETE));
        }
    }

    @Override
    public void resetUserAccounts(final Integer userId) {
        requireNonNull(userId, "userId is required");
        final var reset = fromTransaction(session ->
            session.createNamedMutationQuery(Queries.RESET_USER_ACCOUNTS)
                .setParameter("userId", userId).executeUpdate());
        if (reset > 0) {
            notificationService.raiseEvent(new UserAccountResetEvent(userId));
        }
    }

    @Override
    public List<NavResourceShare> getAllSharedResources() {
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_SHARED_RESOURCES, NavResourceShareEntity.class).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public List<NavResourceShare> getSharedResources(final Integer userId) {
        requireNonNull(userId, "userId is required");
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_SHARED_RESOURCES_FOR_USER, NavResourceShareEntity.class)
                .setParameter("userId", userId).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public NavResourceShare getSharedResource(final Long shareId) {
        return entityById(NavResourceShareEntity.class, shareId).map(MAPPER::fromEntity).orElse(null);
    }

    @Override
    public void syncLocalSharedResources(final List<NavResourceShare> shares) {
        requireNonNull(shares);
        // ensure no paths repeated
        final var uniquePaths =
            shares.stream().collect(toMap(NavResourceShare::getPath, Function.identity())).values();
        inTransaction(session -> {
            final var localAccount = session.get(DeviceAccountEntity.class, localAccountId);
            final var entitiesMap = session
                .createNamedQuery(Queries.GET_LOCAL_SHARED_RESOURCES, NavResourceShareEntity.class)
                .stream().collect(toMap(NavResourceShareEntity::getPath, Function.identity()));
            for (var share : uniquePaths) {
                final var entity = entitiesMap.remove(share.getPath());
                if (entity == null) {
                    // new shares
                    final var newEntity = MAPPER.toEntity(share);
                    newEntity.setAccount(localAccount);
                    session.persist(newEntity);
                    continue;
                }
                if (!entity.getDisplayName().equals(share.getName())
                    || entity.getShareType() != share.getShareType()) {
                    // update properties
                    entity.setDisplayName(share.getName());
                    entity.setShareType(share.getShareType());
                    session.merge(entity);
                }
            }
            // remove unlisted
            entitiesMap.values().forEach(session::remove);
        });
    }

    @Override
    public NavResourceShare createSharedResource(final Integer userId, final NavResourceShare share) {
        requireNonNull(share, "Shared resource data is required");
        final var accountEntity = validAccountEntity(share.getAccountId());
        final var userEntity = validUserEntity(userId);
        validateOwner(userId, accountEntity.getUserId(), "Resouurce can be shared by account owner only");
        final var entity = MAPPER.toEntity(share);
        entity.setAccount(accountEntity);
        entity.setUser(userEntity);
        // direct setting foreign key ids allows skipping post-persitence refresh to ensure the entity is up-to-date
        entity.setAccountId(accountEntity.getAccountId());
        entity.setUserId(userEntity.getUserId());
        inTransaction(session -> session.persist(entity));
        final var result = MAPPER.fromEntity(entity);
        notificationService.raiseEvent(new UserShareCrudEvent(result.getShareId(), result, CrudOperation.CREATE));
        return result;
    }

    @Override
    public NavResourceShare updateSharedResource(final Integer userId, final NavResourceShare share) {
        requireNonNull(share);
        final var entity = validShareEntity(share.getShareId());
        validateOwner(userId, entity.getUserId(), "Shared resource can be edited by owner only");
        entity.setDisplayName(share.getName());
        entity.setShareType(share.getShareType());
        inTransaction(session -> session.merge(entity));
        final var result = MAPPER.fromEntity(entity);
        notificationService.raiseEvent(new UserShareCrudEvent(result.getShareId(), result, CrudOperation.UPDATE));
        return result;
    }

    @Override
    public void removeSharedResource(final Integer userId, final Long shareId) {
        requireNonNull(shareId, "shareId is required");
        final var removed = fromTransaction(session -> {
            final var entity = session.get(NavResourceShareEntity.class, shareId);
            if (entity != null) {
                validateOwner(userId, entity.getUserId(), "Shared resource can be removed by owner only");
                session.remove(entity);
                return true;
            }
            return false;
        });
        if (removed) {
            notificationService.raiseEvent(new UserShareCrudEvent(shareId, null, CrudOperation.DELETE));
        }
    }

    @Override
    public List<NavResourceBookmark> getAllBookmarks() {
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_ALL_BOOKMARKS, NavResourceBookmarkEntity.class).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public List<NavResourceBookmark> getBookmarks(final Integer userId) {
        requireNonNull(userId, "userId is required");
        return fromSession(session ->
            session.createNamedQuery(Queries.GET_USER_BOOKMARKS, NavResourceBookmarkEntity.class)
                .setParameter("userId", userId).getResultList()
        ).stream().map(MAPPER::fromEntity).toList();
    }

    @Override
    public NavResourceBookmark getBookmark(final Long bookmarkId) {
        return entityById(NavResourceBookmarkEntity.class, bookmarkId).map(MAPPER::fromEntity).orElse(null);
    }

    @Override
    public NavResourceBookmark createBookmark(final Integer userId, final NavResourceBookmark bookmark) {
        requireNonNull(bookmark, "Bookmark resource data is required");
        checkArgument(bookmark.getAccountId() != null || bookmark.getShareId() != null,
            "Either accountId or shareId should be defined in bookmark resource");

        final var entity = new NavResourceBookmarkEntity();
        entity.setUser(validUserEntity(userId));
        entity.setUserId(userId);
        entity.setPath(bookmark.getPath());
        entity.setDisplayName(bookmark.getName());
        entity.setFile(bookmark.isFile());
        if (bookmark.getAccountId() != null) {
            // by account
            final var accountEntity = validAccountEntity(bookmark.getAccountId());
            validateOwner(userId, accountEntity.getUserId(), "Resource can be shared by account owner only");
            entity.setAccount(accountEntity);
            entity.setAccountId(accountEntity.getAccountId());
        } else {
            // by share
            final var shareEntity = validShareEntity(bookmark.getShareId());
            entity.setShare(shareEntity);
            entity.setShareId(shareEntity.getShareId());
        }
        inTransaction(session -> session.persist(entity));
        final var result = MAPPER.fromEntity(entity);
        notificationService.raiseEvent(new UserBookmarkCrudEvent(result.getBookmarkId(), result, CrudOperation.CREATE));
        return result;
    }

    @Override
    public NavResourceBookmark updateBookmark(final Integer userId, final NavResourceBookmark bookmark) {
        requireNonNull(bookmark);
        final var entity = validBookmarkEntity(bookmark.getBookmarkId());
        validateOwner(userId, entity.getUserId(), "Bookmark can be edited by owner only");
        entity.setDisplayName(bookmark.getName());
        inTransaction(session -> session.merge(entity));
        final var result = MAPPER.fromEntity(entity);
        notificationService.raiseEvent(new UserBookmarkCrudEvent(result.getBookmarkId(), result, CrudOperation.UPDATE));
        return result;
    }

    @Override
    public void removeBookmark(final Integer userId, final Long bookmarkId) {
        requireNonNull(bookmarkId, "bookmarkId is required");
        final var removed = fromTransaction(session -> {
            final var entity = session.get(NavResourceBookmarkEntity.class, bookmarkId);
            if (entity != null) {
                validateOwner(userId, entity.getUserId(), "Bookmark can be removed by owner only");
                session.remove(entity);
                return true;
            }
            return false;
        });
        if (removed) {
            notificationService.raiseEvent(new UserBookmarkCrudEvent(bookmarkId, null, CrudOperation.DELETE));
        }
    }

    private UserEntity validUserEntity(final Integer userId) {
        requireNonNull(userId, "userId is required");
        return entityById(UserEntity.class, userId)
            .orElseThrow(() -> new IllegalArgumentException("No user found with userId = " + userId));
    }

    private DeviceEntity validDeviceEntity(final Integer deviceId) {
        requireNonNull(deviceId, "deviceId is required");
        checkArgument(!deviceId.equals(localDeviceId), "Requested device is for internal use only.");
        return entityById(DeviceEntity.class, deviceId)
            .orElseThrow(() -> new IllegalArgumentException("No device found with deviceId = " + deviceId));
    }

    private DeviceAccountEntity validAccountEntity(final Integer accountId) {
        requireNonNull(accountId, "accountId is required");
        checkArgument(!accountId.equals(localAccountId), "Requested account is for internal use only.");
        return entityById(DeviceAccountEntity.class, accountId)
            .orElseThrow(() -> new IllegalArgumentException("No account found with accountId = " + accountId));
    }

    private NavResourceShareEntity validShareEntity(final Long shareId) {
        requireNonNull(shareId, "shareId is required");
        return entityById(NavResourceShareEntity.class, shareId)
            .orElseThrow(() -> new IllegalArgumentException("No shared resource found with shareId = " + shareId));
    }

    private NavResourceBookmarkEntity validBookmarkEntity(final Long bookmarkId) {
        requireNonNull(bookmarkId, "bookmarkId is required");
        return entityById(NavResourceBookmarkEntity.class, bookmarkId)
            .orElseThrow(() -> new IllegalArgumentException("No bookmark found with bookmarkId = " + bookmarkId));
    }

    private static void validateOwner(final Integer userId, final Integer ownerId, final String errorMessage) {
        requireNonNull(userId, "userId is required");
        if (!Objects.equals(userId, ownerId)) {
            throw new UnauthorizedException(errorMessage);
        }
    }
}
