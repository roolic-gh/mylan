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
package local.mylan.transport.smb.protocol.smb2;

import java.util.UUID;
import local.mylan.transport.smb.protocol.Flags;
import local.mylan.transport.smb.protocol.Smb2Command;
import local.mylan.transport.smb.protocol.Smb2Header;
import local.mylan.transport.smb.protocol.Smb2Request;
import local.mylan.transport.smb.protocol.fscc.FileInformationClass;

/**
 * Addresses MS-SMB2 (#2.2.37 SMB2 QUERY_INFO Request).
 */
public class Smb2QueryInfoRequest extends Smb2Request {

    private Smb2QueryInfoType infoType;
    private FileInformationClass fileInfoClass;
    private int outputBufferLength;
    private Flags<Smb2QueryAdditionalInfoFlags> additionalInfo;
    private Flags<Smb2QueryInfoFlags> flags;
    private UUID fileId;

    public Smb2QueryInfoRequest() {
        // default
    }

    public Smb2QueryInfoRequest(final Smb2Header header) {
        super(header);
    }

    @Override
    protected Smb2Command command() {
        return Smb2Command.SMB2_QUERY_INFO;
    }

    public Smb2QueryInfoType infoType() {
        return infoType;
    }

    public void setInfoType(final Smb2QueryInfoType infoType) {
        this.infoType = infoType;
    }

    public FileInformationClass fileInfoClass() {
        return fileInfoClass;
    }

    public void setFileInfoClass(final FileInformationClass fileInfoClass) {
        this.fileInfoClass = fileInfoClass;
    }

    public int outputBufferLength() {
        return outputBufferLength;
    }

    public void setOutputBufferLength(final int outputBufferLength) {
        this.outputBufferLength = outputBufferLength;
    }

    public Flags<Smb2QueryAdditionalInfoFlags> additionalInfo() {
        return additionalInfo;
    }

    public void setAdditionalInfo(
        final Flags<Smb2QueryAdditionalInfoFlags> additionalInfo) {
        this.additionalInfo = additionalInfo;
    }

    public Flags<Smb2QueryInfoFlags> flags() {
        return flags;
    }

    public void setFlags(
        final Flags<Smb2QueryInfoFlags> flags) {
        this.flags = flags;
    }

    public UUID fileId() {
        return fileId;
    }

    public void setFileId(final UUID fileId) {
        this.fileId = fileId;
    }
}
