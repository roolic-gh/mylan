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
package local.mylan.transport.smb.protocol.details;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import local.mylan.common.api.Credentials;
import local.mylan.transport.smb.api.Connection;
import local.mylan.transport.smb.api.TreeConnect;

/**
 * Client Session Details. Addresses MS-SMB2 (#3.2.1.3 Per Session).
 */
public class SessionDetails {

    private final Map<String, TreeConnect> treeConnects = new ConcurrentHashMap<>();
    private final Map<Long, OpenDetails> opens = new ConcurrentHashMap<>();

    private Long sessionId;
    private byte[] sessionKey;
    private boolean signingRequired;
    private Connection connection;
    private Credentials userCredentials;
    private boolean anonymous;
    private boolean guest;

    //SMB 3.x +
    private Set<ChannelDetails> channels;
    private String channelSequence;
    private boolean encryptData;
    private byte[] encryptionKey;
    private byte[] decryptionKey;
    private byte[] signingKey;
    private byte[] applicationKey;

    // SMB 3.1.1 +
    private byte[] preauthIntegrityHashValue;
    private byte[] fullSessionKey;

    // Non-spec
    private Long previousSessionId;

    public Long sessionId() {
        return sessionId;
    }

    public void setSessionId(final Long sessionId) {
        this.sessionId = sessionId;
    }

    public Long previousSessionId() {
        return previousSessionId;
    }

    public void setPreviousSessionId(final Long previousSessionId) {
        this.previousSessionId = previousSessionId;
    }

    public Map<String, TreeConnect> treeConnects() {
        return treeConnects;
    }

    public byte[] sessionKey() {
        return sessionKey;
    }

    public void setSessionKey(final byte[] sessionKey) {
        this.sessionKey = sessionKey;
    }

    public byte[] signingKey() {
        return signingKey;
    }

    public void setSigningKey(final byte[] signingKey) {
        this.signingKey = signingKey;
    }

    public boolean signingRequired() {
        return signingRequired;
    }

    public void setSigningRequired(final boolean signingRequired) {
        this.signingRequired = signingRequired;
    }

    public boolean encryptData() {
        return encryptData;
    }

    public void setEncryptData(final boolean encryptData) {
        this.encryptData = encryptData;
    }

    public byte[] encryptionKey() {
        return encryptionKey;
    }

    public void setEncryptionKey(final byte[] encryptionKey) {
        this.encryptionKey = encryptionKey;
    }

    public byte[] decryptionKey() {
        return decryptionKey;
    }

    public void setDecryptionKey(final byte[] decryptionKey) {
        this.decryptionKey = decryptionKey;
    }

    public byte[] applicationKey() {
        return applicationKey;
    }

    public void setApplicationKey(final byte[] applicationKey) {
        this.applicationKey = applicationKey;
    }

    public byte[] preauthIntegrityHashValue() {
        return preauthIntegrityHashValue;
    }

    public void setPreauthIntegrityHashValue(final byte[] preauthIntegrityHashValue) {
        this.preauthIntegrityHashValue = preauthIntegrityHashValue;
    }

    public byte[] fullSessionKey() {
        return fullSessionKey;
    }

    public void setFullSessionKey(final byte[] fullSessionKey) {
        this.fullSessionKey = fullSessionKey;
    }

    public Connection connection() {
        return connection;
    }

    public void setConnection(final Connection connection) {
        this.connection = connection;
    }

    public Credentials userCredentials() {
        return userCredentials;
    }

    public void setUserCredentials(final Credentials userCredentials) {
        this.userCredentials = userCredentials;
    }

    public Map<Long, OpenDetails> opens() {
        return opens;
    }

    public boolean anonymous() {
        return anonymous;
    }

    public void setAnonymous(final boolean anonymous) {
        this.anonymous = anonymous;
    }

    public boolean guest() {
        return guest;
    }

    public void setGuest(final boolean guest) {
        this.guest = guest;
    }
}
