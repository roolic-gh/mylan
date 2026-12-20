/*
  Copyright 2026 Ruslan Kashapov

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      https://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
*/

import { Client } from "./client.js";
import { SseHandler } from "./sse-handler.js";
import { MaterialUi, reportDiscoveryStatus } from "./material-ui.js";
import { User } from "./user.js";
import { byId, report, reportError } from "./utils.js";

export class App {
    ui = null;
    client = null;
    user = null;
    sse = null;
    streamCtx = null;
    nav = null;

    constructor(selfContext, restContext, sseContext, streamContext) {
        this.ui = new MaterialUi();
        this.client = new Client(restContext);
        this.user = new User();
        this.sse = new SseHandler(sseContext);
        this.streamCtx = streamContext;
    }

    init() {
        this.ui.init(this);
        this.client.getCurrentUser((currentUser) => {
            this.setUserAndToken(currentUser, this.client.token);
            this.refresh();
        });
    }

    login() {
        if (this.ui.loginModal()) {
            const creds = this.ui.credsFromModal();
            this.client.signIn(creds, creds.persist, (response) => {
                this.client.setToken(response.authToken, creds.persist);
                this.setUserAndToken(response.user, response.authToken);
                this.refresh();
                if (response.mustChangePassword) {
                    this.ui.notifyPasswordChangeRequired();
                }
            });
        }
    }

    logout() {
        this.client.signOut((response) => report("Server session terminated."));
        this.setUserAndToken({ userId: null }, null);
        this.refresh();
    }

    isUserGuest() {
        return !this.user || this.user.isGuest;
    }

    isUserAdmin() {
        return this.user && this.user.isAdmin;
    }

    setUserAndToken(user, token) {
        this.user.reset(user);
        this.ui.applyUser(this.user, this);
        if (user.userId && token) {
            this.sse.setToken(token);
            document.cookie = "SID=" + token;
        } else {
            this.client.clearToken();
            this.sse.clearToken();
            document.cookie = "SID=; Max-Age=0";
        }
    }

    updatePassword() {
        if (this.ui.updatePasswordModal()) {
            const payload = this.ui.newPasswordFromModal();
            if (payload) {
                this.client.updateUserPassword(payload, () => {
                    report("Password updated. Please re-login.");
                    this.ui.closeModal();
                });
            }
        }
    }

    updateUserProfile() {
        if (this.ui.userProfileModal(this.user)) {
            this.client.updateUserDetails(
                this.ui.userProfileFromModal(),
                (updatedUser) => {
                    this.user.reset(updatedUser);
                    this.ui.applyUser(this.user, this);
                });
        }
    }

    refresh() {
        const navId = getNav();
        if (navId.startsWith("home")) {
            this.home(navId);
        } else if (!this.isUserGuest() && navId.startsWith("manage")) {
            this.manage(navId);
        } else if (navId.startsWith("browse-")) {
            const subs = navId.substring(7).split("/");
            const path = "/" + (subs.length > 2 ? subs.slice(2).join("/") : "");
            this.browse(subs[0], subs[1], path);
        } else {
            this.home();
        }
    }

    home(navId) {
        this.ui.homeTabs(this, navId);
    }

    homeTab(navId) {
        setNav(navId);
        this.ui.highlight("browse");
        if (navId === "home-bookmarks") {
            this.client.getBookmarkList((bookmarks) => this.ui.drawBookmarkList(bookmarks, this));
        } else if (navId === "home-history") {
            // TODO HISTORY
            console.log("History");
        } else {
            this.client.getShareList((shares) => this.ui.drawShareList(shares, this));
        }
    }

    manage(navId) {
        if (this.isUserGuest()) {
            this.home();
        } else {
            this.ui.manageTabs(this, navId);
        }
    }

    manageTab(navId) {
        setNav(navId)
        this.ui.highlight("manage");
        if (navId === "manage-accounts") {
            if (!this.ui.devices) {
                // required for account modal
                this.client.getDeviceList((devices) => this.ui.setDeviceSelectors(devices));
            }
            this.client.getAccountList((accounts) => this.ui.drawAccountList(accounts, this));
        } else if (navId === "manage-shares") {
            this.client.getUserShareList((shares) => this.ui.drawManageShareList(shares, this));
        } else if (navId === "manage-bookmarks") {
            this.client.getBookmarkList((bookmarks) => this.ui.drawManageBookmarkList(bookmarks, this));
        } else if (navId === "manage-users" && this.isUserAdmin()) {
            this.client.getUserList((users) => this.ui.drawUserList(users, this));
        } else {
            this.client.getDeviceList((devices) => {
                this.ui.setDeviceSelectors(devices);
                this.ui.drawDevicesList(devices, this);
            });
        }
    }

    browse(by, id, path) {
        if (by === "account" && !this.isUserGuest()) {
            this.browseAccount(id, path);
        } else if (by === "share") {
            this.browseShare(id, path);
        } else if (by === "bookmark") {
            this.browseBookmark(id, path);
        } else {
            this.home()
        }
    }

    startDiscovery() {
        this.client.startDiscovery((status) => {
            this.sse.waitForEvent("discovery-status", reportDiscoveryStatus)
            report("Discovery started.")
        });
    }


    editAccount(account) {
        this.ui.accountModal(account);
    }

    updateAccount() {
        this.client.createOrUpdateAccount(this.ui.accountFromModal(), (response) => {
            this.ui.closeModal();
            this.manage("manage-accounts");
        });
    }

    unlockAccount(account) {
        if (this.ui.unlockAccountModal(account)) {
            this.client.unlockAccount(this.ui.unlockAccountFromModal(), (response) => {
                report("Account unlocked.")
                this.ui.closeModal();
                this.ui.updateAccountListItem(response, this);
            });
        }
    }

    lockAccount(account) {
        this.client.lockAccount(account.accountId, (response) => {
            report("Account locked.")
            this.ui.updateAccountListItem(response, this);
        });
    }

    deleteAccount(account) {
        // TODo confirm dialog
        this.client.deleteAccount(account.accountId, (response) => {
            report("Account deleted.")
            this.ui.deleteAccountListItem(account.accountId);
        });
    }

    browseAccount(accountId, path) {
        this.client.readDirByAccount(accountId, path ? path : "", (response) => {
            setNav("browse-account/" + accountId + (path ? path : "/"));
            this.ui.drawDir(response, new NavHelper(this, response));
        });
    }

    editShare(share, fileId) {
        this.ui.shareModal(share, fileId);
    }

    updateShare() {
        const share = this.ui.shareFromModal();
        this.client.createOrUpdateShare(share, (response) => {
            this.ui.closeModal();
            report(share.shareId ? "Share updated" : "Resource shared");
            this.refresh();
        });
    }

    deleteShare(shareId, fileId) {
        // TODO confirm dialog
        this.client.deleteShare(shareId, () => {
            report("Share deleted.");
            this.refresh();
        });
    }

    browseShare(shareId, path) {
        this.client.readDirByShare(shareId, path ? path : "", (response) => {
            setNav("browse-share/" + shareId + (path ? path : "/"));
            this.ui.drawDir(response, new NavHelper(this, response));
        });
    }

    editBookmark(bookmark, fileId) {
        this.ui.bookmarkModal(bookmark, fileId);
    }

    updateBookmark() {
        const bookmark = this.ui.bookmarkFromModal();
        this.client.createOrUpdateBookmark(bookmark, (response) => {
            this.ui.closeModal();
            report(bookmark.bookmarkId ? "Bookmark updated" : "Bookmark created");
            this.refresh();
        });
    }

    deleteBookmark(bookmarkId, fileId) {
        // TODO confirm dialog
        this.client.deleteBookmark(bookmarkId, () => {
            report("Bookmark deleted.");
            this.refresh();
        });
    }

    browseBookmark(bookmarkId, path) {
        this.client.readDirByBookmark(bookmarkId, path ? path : "", (response) => {
            setNav("browse-bookmark/" + bookmarkId + (path ? path : "/"));
            this.ui.drawDir(response, new NavHelper(this, response));
        });
    }

    refreshDir(sortBy, toggleSortDirection) {
        this.ui.reDrawDir(sortBy, toggleSortDirection);
    }

    download(sourceId) {
        window.open(this.streamCtx + "/bin/" + sourceId + "?download", "_parent");
    }

    addUser() {
        if (this.ui.newUserModal()) {
            this.client.createUser(
                this.ui.newUserFromModal(),
                (response) => {
                    this.ui.closeModal();
                    this.refresh();
                });
        }
    }

    resetUserPassword(user) {
        this.client.resetUserPassword(user.userId,
            (response) => report("Password for user @" + user.username + " was reset."));
    }

    setUserEnabled(user, enabled) {
        this.client.updateUserStatus(
            { userId: user.userId, disabled: !enabled },
            (response) => {
                report("User @" + user.username + " " + (enabled ? "enabled." : "disabled."));
                user.disabled = !enabled;
                this.ui.updateUserListItem(user, this);
            });
    }

    deleteUser(user) {
        // TODO delete confirm dialog
        this.client.deleteUser(user.userId, () => {
            report("User @" + user.username + " deleted.");
            this.ui.deleteUserListItem(user.userId);
        });
    }
}

class NavHelper {
    app = null;
    topType = null;
    account = null;
    topRes = null;
    browseFunc = null;
    shortcutFunc = null;
    browseAccountAction = null;
    browseShareAction = null;
    canShare = false;
    canBookmark = false;

    constructor(app, dir) {
        this.app = app;
        this.canBookmark = app.user && !app.user.isGuest;
        if (dir.account) {
            this.topType = "account";
            this.account = dir.account;
            const accountId = this.account.accountId;
            this.browseFunc = (path) => app.browseAccount(accountId, path);
            this.shortcutFunc = (path, callback) => app.client.shortcutByAccount(accountId, path, callback);
            this.canShare = true;
        } else {
            this.topRes = dir.topResource;
            if (this.topRes.accountId) {
                this.browseAccountAction = () => app.browseAccount(this.topRes.accountId);
            }
            if (this.topRes && this.topRes.shareId && !this.topRes.bookmarkId) {
                this.topType = "share";
                const shareId = this.topRes.shareId;
                this.browseFunc = (path) => app.browseShare(shareId, path);
                this.shortcutFunc = (path, callback) => app.client.shortcutByShare(shareId, path, callback);

            } else if (this.topRes.bookmarkId) {
                this.topType = "bookmark";
                const bookmarkId = this.topRes.bookmarkId;
                this.browseFunc = (path) => app.browseBookmark(bookmarkId, path);
                this.shortcutFunc = (path, callback) => app.client.shortcutByBookmark(bookmarkId, path, callback);
                if (this.topRes.shareId) {
                    this.browseShareAction = () => app.browseShare(this.topRes.shareId);
                }
            }
        }
    }

    download(path) {
        this.shortcutFunc(path, (response) => this.app.download(response.shortcut));
    }

    goto(path) {
        this.browseFunc(path);
    }

    topResource() {
        return this.account ? this.account : this.topRes;
    }

    defaultBackToListAction() {
        return this.account ? () => this.app.listResources("resources-accounts") : () => this.app.dashboard();
    }

    editShare(file) {
        if (file.shareId) {
            this.app.client.getShare(file.shareId, (response) => this.app.editShare(response, file.fileId));
        } else {
            this.app.editShare({
                name: file.name,
                path: file.path,
                file: file.file,
                shareType: "ALL",
                accountId: this.account.accountId,
                accountUsername: this.account.username,
                deviceIdentifier: this.account.deviceIdentifier
            }, file.fileId);
        }
    }

    stopShare(file) {
        this.app.deleteShare(file.shareId, file.fileId);
    }

    editBookmark(file) {
        if (file.bookmarkId) {
            this.app.client.getBookmark(file.bookmarkId, (response) => this.app.editBookmark(response, file.fileId));
        } else {
            const bookmark = {
                name: file.name,
                path: file.path,
                file: file.file
            };
            if (this.account) {
                // by account
                bookmark.accountId = this.account.accountId;
                bookmark.accountUsername = this.account.username;
                bookmark.deviceIdentifier = this.account.deviceIdentifier;
            } else {
                if (this.topRes.shareId) {
                    // by share or bookmark referencing share
                    bookmark.shareId = this.topRes.shareId;
                    bookmark.shareName = this.topRes.bookmarkId ? this.topRes.shareName : this.topRes.name;
                } else if (this.topRes.accountId) {
                    // by account or bookmark bookmark referencing account
                    bookmark.accountId = this.topRes.accountId;
                    bookmark.accountUsername = this.topRes.bookmarkId
                        ? this.topRes.accountUsername : this.topRes.username;
                }
                if (this.topRes.bookmarkId) {
                    // set full path to reference if by bookmark
                    bookmark.path = this.topRes.path + file.path;
                }
                bookmark.deviceIdentifier = this.topRes.deviceIdentifier;
            }
            this.app.editBookmark(bookmark, file.fileId);
        }
    }

    deleteBookmark(file) {
        this.app.deleteBookmark(file.bookmarkId, file.fileId);
    }
}

function setNav(value) {
    if (getNav() != value) {
        window.history.pushState({ nav: value }, null, "?" + value);
    }
}

function getNav() {
    const search = window.location.search;
    if (search != null && search.length > 1) {
        return search.substring(1);
    }
    return "";
}
