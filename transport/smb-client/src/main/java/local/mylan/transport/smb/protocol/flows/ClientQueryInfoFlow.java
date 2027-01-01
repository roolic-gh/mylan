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
package local.mylan.transport.smb.protocol.flows;

import io.netty.buffer.Unpooled;
import java.util.UUID;
import local.mylan.transport.smb.exceptions.SmbException;
import local.mylan.transport.smb.handler.codec.FsccCodecUtils;
import local.mylan.transport.smb.protocol.Flags;
import local.mylan.transport.smb.protocol.Smb2Request;
import local.mylan.transport.smb.protocol.Smb2Response;
import local.mylan.transport.smb.protocol.SmbError;
import local.mylan.transport.smb.protocol.fscc.FileInformation;
import local.mylan.transport.smb.protocol.fscc.FileInformationClass;
import local.mylan.transport.smb.protocol.smb2.Smb2QueryInfoRequest;
import local.mylan.transport.smb.protocol.smb2.Smb2QueryInfoResponse;
import local.mylan.transport.smb.protocol.smb2.Smb2QueryInfoType;

public class ClientQueryInfoFlow extends AbstractClientFlow<FileInformation> {

    private final FileInformationClass fic;
    private final UUID fileId;

    public ClientQueryInfoFlow(final RequestSender sender, final UUID fileId, final FileInformationClass fic) {
        super(sender);
        this.fileId = fileId;
        this.fic = fic;
    }

    @Override
    protected Smb2Request initialRequest() {
        final var request = new Smb2QueryInfoRequest();
        request.setInfoType(Smb2QueryInfoType.SMB2_0_INFO_FILE);
        request.setFlags(new Flags<>());
        request.setAdditionalInfo(new Flags<>());
        request.setFileId(fileId);
        request.setFileInfoClass(fic);
        request.setOutputBufferLength(65535);
        return request;
    }

    @Override
    public void handleResponse(final Smb2Response response) {
        try {
            if (response instanceof Smb2QueryInfoResponse info) {
                final var status = info.header().status();
                if (status != SmbError.STATUS_SUCCESS) {
                    throw new SmbException("QueryInfo failed with status " + status);
                }
                final var buf = Unpooled.wrappedBuffer(info.encoded());
                completeFuture.set(FsccCodecUtils.decodeFileInformation(buf, fic));
            } else {
                throw new SmbException("Unexpected QueryInfo response" + response);
            }
        } catch (Exception e) {
            completeFuture.setException(e);
        }
    }
}
