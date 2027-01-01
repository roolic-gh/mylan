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

import local.mylan.transport.smb.protocol.Smb2Command;
import local.mylan.transport.smb.protocol.Smb2Header;
import local.mylan.transport.smb.protocol.Smb2Response;

/**
 * Addresses MS-SMB2 (# 2.2.20 SMB2 READ Response).
 */
public class Smb2ReadResponse extends Smb2Response {

    boolean rdmaTranform;
    private int remaining;
    private byte[] data;

    public Smb2ReadResponse() {
        // default
    }

    public Smb2ReadResponse(final Smb2Header header) {
        super(header);
    }

    @Override
    protected Smb2Command command() {
        return Smb2Command.SMB2_READ;
    }

    public boolean isRdmaTranform() {
        return rdmaTranform;
    }

    public void setRdmaTranform(final boolean rdmaTranform) {
        this.rdmaTranform = rdmaTranform;
    }

    public int remaining() {
        return remaining;
    }

    public void setRemaining(final int remaining) {
        this.remaining = remaining;
    }

    public byte[] data() {
        return data;
    }

    public void setData(final byte[] data) {
        this.data = data;
    }
}
