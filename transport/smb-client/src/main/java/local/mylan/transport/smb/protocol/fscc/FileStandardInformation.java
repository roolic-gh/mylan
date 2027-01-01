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
package local.mylan.transport.smb.protocol.fscc;

/**
 * Addresses MS-FSCC #2.4.47 FileStandardInformation.
 */
public class FileStandardInformation implements FileInformation, HasFileStandardInformation {
    private long allocationSize;
    private long endOfFile;
    private int numberOfLinks;
    private boolean isDeletePending;
    private boolean isDirectory;

    @Override
    public long allocationSize() {
        return allocationSize;
    }

    @Override
    public void setAllocationSize(final long allocationSize) {
        this.allocationSize = allocationSize;
    }

    @Override
    public long endOfFile() {
        return endOfFile;
    }

    @Override
    public void setEndOfFile(final long endOfFile) {
        this.endOfFile = endOfFile;
    }

    @Override
    public int numberOfLinks() {
        return numberOfLinks;
    }

    @Override
    public void setNumberOfLinks(final int numberOfLinks) {
        this.numberOfLinks = numberOfLinks;
    }

    @Override
    public boolean isDeletePending() {
        return isDeletePending;
    }

    @Override
    public void setDeletePending(final boolean deletePending) {
        isDeletePending = deletePending;
    }

    @Override
    public boolean isDirectory() {
        return isDirectory;
    }

    @Override
    public void setDirectory(final boolean directory) {
        isDirectory = directory;
    }
}
