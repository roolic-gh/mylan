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

import { byId, nextId, report, reportError } from "./utils.js";

export class MaterialUi {
    curUser = null;
    curModal = null;
    devices = null;
    homeTab = null;
    manageTab = null;
    navDir = null;
    navHelper = null;
    sortBy = "name";
    sortAsc = true;
    browseRefAction = null;

    init(app) {
        intiDropdDowns(document);
        M.Modal.init(document.querySelectorAll(".modal"), {
            onOpenStart: M.updateTextFields, onOpenEnd: modalFocusFirst,
            onCloseEnd: () => { this.curModal = null }
        });
        byId("password-input").onkeydown = (evt) => onEnterClickButton(evt, "login-button");
        byId("unlock-key-input").onkeydown = (evt) => onEnterClickButton(evt, "unlock-button");
    }

    highlight(menuItem) {
        setActive("browse-menu-item", menuItem === "browse");
        setActive("manage-menu-item", menuItem === "manage");
    }

    loginModal() {
        if (!this.curModal) {
            this.clearCreds();
        }
        return !this.openModal('login-modal');
    }

    credsFromModal() {
        return {
            username: byId('username-input').value,
            password: byId('password-input').value,
            persist: byId('rememberme-input').checked
        };
    }

    clearCreds() {
        byId('username-input').value = "";
        byId('password-input').value = "";
        byId('rememberme-input').checked = false;
    }

    applyUser(user, app) {
        // todo dont store user here
        this.curUser = user;

        if (user.isGuest) {
            byId("user-dropdown").replaceChildren(a("Login", () => app.login(), "login"));
        } else {
            byId("user-dropdown").replaceChildren(
                a("Edit Profile", () => app.updateUserProfile(), "manage_accounts"),
                a("Change Password", () => app.updatePassword(), "password"),
                a("Logout", () => app.logout(), "logout"));
        }
        setVisible("manage-menu-item", !user.isGuest);
        byId("user-icon").innerHTML = user.isGuest ? "help_outline" : "account_circle";
        byId("user-name").textContent = user.isGuest ? "Guest" : user.displayName;

        this.closeModal();
        this.clearCreds();
    }

    updatePasswordModal() {
        if (!this.curModal) {
            ['old-password-input', 'new-password-input', 'repeat-new-password-input']
                .forEach(id => byId(id).value = "");
        }
        return !this.openModal('change-password-modal');
    }

    newPasswordFromModal() {
        const oldPass = byId('old-password-input').value;
        const newPass = byId('new-password-input').value;
        const repPass = byId('repeat-new-password-input').value;
        if (!oldPass || !newPass) {
            return null;
        }
        if (newPass != repPass) {
            reportError("Repeat password missmatch.")
            return null;
        }
        return { userId: this.curUser.id, oldPassword: oldPass, newPassword: newPass };
    }

    updateUserProfileModal() {
        if (!this.curModal) {
            byId("edit-displayname-input").value = this.curUser.displayName;
        }
        return !this.openModal('edit-profile-modal');
    }

    userProfileFromModal() {
        return { userId: this.curUser.id, displayName: byId('edit-displayname-input').value };
    }

    homeTabs(app, curTab) {
        if (app.isUserGuest()) {
            setContent([div("home-shares")]);
            app.homeTab("home-shares");
        } else {
            const tabs = [
                { id: "shares", label: "Shares" },
                { id: "bookmarks", label: "Bookmarks" },
                { id: "history", label: "History" }
            ];
            setTabs("home-", tabs, id => { this.homeTab = id; app.homeTab(id); }, curTab ? curTab : this.homeTab);
        }
    }

    manageTabs(app, curTab) {
        const tabs = [
            { id: "devices", label: "Devices" },
            { id: "accounts", label: "Accounts" },
            { id: "shares", label: "Shares" },
            { id: "bookmarks", label: "Bookmarks" }
        ];
        if (app.isUserAdmin()) {
            tabs.push({ id: "users", label: "Users" });
        } else if (this.manageTab === "manage-users") {
            this.manageTab = "manage-devices";
        }
        setTabs("manage-", tabs, id => { this.manageTab = id; app.manageTab(id); }, curTab ? curTab : this.manageTab);
    }

    drawDevicesList(devices, app) {
        const content = devices && devices.length > 0
            ? table(devices, deviceListRow, ["ID", "Hostname", "IP Address(es)", "Protocol", "State"])
            : elmWithContent("No suitable devices found. Try running discovery then refresh the page.");
        setContent([
            h2("Devices"),
            fixedBtn("discovery-btn", "Start device discovery", "cloud_sync", () => app.startDiscovery()),
            content
        ], "manage-devices");
    }

    setDeviceSelectors(devices) {
        this.devices = devices;
        const deviceSelector = byId("account-device-input");
        deviceSelector.innerHTML = "";
        devices.filter(device => device.protocol != "LOCAL")
            .forEach(device => {
                const option = document.createElement("option");
                option.value = device.deviceId;
                option.text = device.identifier + " (" + device.protocol + ")";
                deviceSelector.add(option);
            });
        M.FormSelect.init(deviceSelector, {});
    }

    drawAccountList(accounts, app) {
        const content = accounts && accounts.length > 0
            ? table(accounts, (acc) => accountListRow(acc, app), ["ID", "Username @ Device", "Lock State", "Status", ""])
            : elmWithContent("i", "You have no device accounts to manage. Add one.");
        setContent([
            h2("Device Accounts"),
            fixedBtn("new-account-btn", "Add new account", "person_add_alt", () => app.editAccount()),
            content
        ], "manage-accounts");
    }

    updateAccountListItem(account, app) {
        replaceById(accountListRow(account, app));
    }

    deleteAccountListItem(accountId) {
        byId("tr-account-" + accountId).remove();
    }

    accountModal(account) {
        byId("account-id-input").value = account ? account.accountId : "";
        const deviceSelector = byId("account-device-input");
        deviceSelector.value = account ? account.deviceId : "";
        M.FormSelect.init(deviceSelector, {});
        byId("account-username-input").value = account ? account.username : "";
        byId("account-password-input").value = "";
        byId("account-key-input").value = "";
        byId("account-validate-input").checked = true;
        byId("account-modal-header").innerHTML = account ? "Edit Account" : "New Account";
        byId("account-modal-action-btn").text = account ? "Update Account" : "Create Account";
        this.openModal("account-modal");
    }

    accountFromModal() {
        return {
            accountId: byId("account-id-input").value,
            deviceId: byId("account-device-input").value,
            username: byId("account-username-input").value,
            password: byId("account-password-input").value,
            key: byId("account-key-input").value,
            validate: byId("account-validate-input").checked
        };
    }

    unlockAccountModal(account) {
        if (!this.curModal) {
            byId("unlock-account-id-input").value = account.accountId;
            byId("unlock-key-input").value = "";
        }
        return !this.openModal("unlock-account-modal");
    }

    unlockAccountFromModal() {
        return {
            accountId: byId("unlock-account-id-input").value,
            key: byId("unlock-key-input").value
        };
    }

    drawShareList(shares, app) {
        this.browseRefAction = () => app.home("home-shares");
        shares.sort(sorter(null, true));
        const content = shares.length > 0
            ? table(shares, (share) => shareListRow(share, app, true))
            : elmWithContent("i", "No shared resources available for browsing.");
        setContent([h2("Shared Resources"), content], "home-shares");
    }

    drawManageShareList(shares, app) {
        this.browseRefAction = () => app.manage("manage-shares");
        shares.sort(sorter(null, true));
        const content = shares.length > 0
            ? table(shares, (share) => manageShareListRow(share, app), ["ID", "Name", "Account", "Path", "Scope", ""])
            : elmWithContent("i", "You have no shared resources to manage.");
        setContent([h2("Shared Resources"), content], "manage-shares");
    }

    shareModal(share, fileId) {
        byId("share-id-input").value = share.shareId ? share.shareId : "";
        byId("share-file-id-input").value = fileId ? fileId : "";
        byId("share-name-input").value = share.name;
        byId("share-path-input").value = share.path;
        const shareTypeSelector = byId("share-type-input");
        shareTypeSelector.value = share.shareType;
        M.FormSelect.init(shareTypeSelector, {});
        byId("share-account-input").value = share.accountUsername + " @ " + share.deviceIdentifier;
        byId("share-account-id-input").value = share.accountId;
        byId("share-is-file-input").value = share.file ? "true" : "";
        byId("share-modal-header").innerHTML = share.shareId ? "Edit Share" : "New Share";
        byId("share-modal-action-btn").text = share.shareId ? "Update" : "Create";
        this.openModal("share-modal");
    }

    shareFromModal() {
        return {
            shareId: byId("share-id-input").value,
            fileId: byId("share-file-id-input").value,
            name: byId("share-name-input").value,
            path: byId("share-path-input").value,
            shareType: byId("share-type-input").value,
            accountId: byId("share-account-id-input").value,
            file: byId("share-is-file-input").value === "true"
        };
    }

    drawBookmarkList(bookmarks, app) {
        this.refAction = () => app.home("home-bookmarks");
        bookmarks.sort(sorter(null, true));
        const content = bookmarks.length > 0
            ? table(bookmarks, (bookmark) => bookmarkListRow(bookmark, app))
            : elmWithContent("i", "You have no bookmarks to browse.");
        setContent([h2("Bookmarks"), content], "home-bookmarks");
    }

    drawManageBookmarkList(bookmarks, app) {
        this.refAction = () => app.manage("manage-bookmarks");
        bookmarks.sort(sorter(null, true));
        const content = bookmarks.length > 0
            ? table(bookmarks, (bookmark) => manageBookmarkListRow(bookmark, app), ["ID", "Name", "Reference", "Path", ""])
            : elmWithContent("i", "You have no bookmarks to manage.");
        setContent([h2("Bookmarks"), content], "manage-bookmarks");
    }

    bookmarkModal(bookmark, fileId) {
        byId("bookmark-id-input").value = bookmark.bookmarkId ? bookmark.bookmarkId : "";
        byId("bookmark-file-id-input").value = fileId ? fileId : "";
        byId("bookmark-name-input").value = bookmark.name;
        byId("bookmark-path-input").value = bookmark.path;
        byId("bookmark-account-id-input").value = bookmark.accountId ? bookmark.accountId : "";
        byId("bookmark-share-id-input").value = bookmark.shareId ? bookmark.shareId : "";
        byId("bookmark-is-file-input").value = bookmark.file ? "true" : "";
        if (bookmark.accountId) {
            byId("bookmark-ref-icon").innerHTML = "account_box";
            byId("bookmark-ref-label").innerHTML = "Account";
            byId("bookmark-ref-input").value = bookmark.accountUsername + " @ " + bookmark.deviceIdentifier;
        } else {
            byId("bookmark-ref-icon").innerHTML = "folder_special";
            byId("bookmark-ref-label").innerHTML = "Share";
            byId("bookmark-ref-input").value = bookmark.shareName + " @ " + bookmark.deviceIdentifier;
        }
        byId("bookmark-modal-header").innerHTML = bookmark.bookmarkId ? "Edit Bookmark" : "New Bookmark";
        byId("bookmark-modal-action-btn").text = bookmark.bookmarkId ? "Update" : "Create";
        this.openModal("bookmark-modal");
    }

    bookmarkFromModal() {
        return {
            bookmarkId: byId("bookmark-id-input").value,
            fileId: byId("bookmark-file-id-input").value,
            name: byId("bookmark-name-input").value,
            path: byId("bookmark-path-input").value,
            accountId: byId("bookmark-account-id-input").value,
            shareId: byId("bookmark-share-id-input").value,
            file: byId("bookmark-is-file-input").value === "true"
        };
    }

    drawUserList(users, app) {
        setContent([
            h2("Users"),
            fixedBtn("new-user-btn", "Add new user", "person_add", () => app.addUser()),
            table(users, (user) => userListRow(user, app), ["ID", "Username", "Display Name", "Role", "Status", ""])
        ], "manage-users");
    }

    updateUserListItem(user, app) {
        replaceById(userListRow(user, app));
    }

    deleteUserListItem(userId) {
        byId("tr-user-" + userId).remove();
    }

    newUserModal() {
        if (!this.curModal) {
            byId('new-username-input').value = "";
            byId('new-displayname-input').value = "";
            byId('new-isadmin-input').checked = false;
        }
        return !this.openModal('new-user-modal');
    }

    newUserFromModal() {
        return {
            username: byId('new-username-input').value,
            displayName: byId('new-displayname-input').value,
            admin: byId('new-isadmin-input').checked
        };
    }

    drawDir(dir, helper) {
        this.highlight("browse");
        this.navDir = enumerateDirFiles(dir);
        this.navHelper = helper;
        this.drawDirDetails(dir, helper);
    }

    reDrawDir(newSortBy, toggleSortDirection) {
        if (this.navDir) {
            if (newSortBy) {
                this.sortBy = newSortBy;
            }
            if (toggleSortDirection) {
                this.sortAsc = !this.sortAsc;
            }
            this.drawDirDetails(this.navDir, this.navHelper);
        }
    }

    drawDirDetails(dir, helper) {
        setContent(fromTemplate("nav-dir-template"));
        setContent(
            navBreadcrumbs(this.browseRefAction ? this.browseRefAction : helper.defaultBackToListAction(), dir.path, helper),
            "nav-dir-breadcrumbs");
        const content = [];
        if (dir.subDirs && dir.subDirs.length > 0) {
            dir.subDirs.sort(sorter("name", this.sortAsc));
            content.push(table(dir.subDirs, d => navSubdirRow(d, helper)));
        }
        if (dir.files && dir.files.length > 0) {
            dir.files.sort(sorter(this.sortBy, this.sortAsc));
            content.push(table(dir.files, f => navFileRow(f, helper)));
        }
        if (content.length > 0) {
            setVisible("nav-dir-actions", true);
            const selector = byId("dir-sortby-selector");
            selector.value = this.sortBy;
            M.FormSelect.init(selector, {});
            byId("dir-sort-dir-link").append(icon(this.sortAsc ? "arrow_upward" : "arrow_downward"));
        } else {
            content.push(elmWithContent("i", "Directory is empty"));
        }
        setContent(content, "nav-dir-tables");
    }

    updateFileAndRefreshDir(fileId, propName, propValue) {
        if (this.navDir) {
            this.navDir = updateDirFile(this.navDir, fileId, propName, propValue);
            this.drawDirDetails(this.navDir, this.navHelper);
        }
    }

    openModal(id) {
        // return false if already open, otherwise open and return true
        if (this.curModal == id) {
            return false;
        }
        this.closeModal(); // ensure single modal is active
        M.Modal.getInstance(byId(id)).open();
        this.curModal = id;
        return true;
    }

    closeModal() {
        if (this.curModal) {
            M.Modal.getInstance(byId(this.curModal)).close();
            this.curModal = null;
        }
    }

    notifyPasswordChangeRequired() {
        M.toast({ html: "Password change is required" });
        this.openModal("change-password-modal")
    }
}

function intiDropdDowns(source) {
    M.Dropdown.init(source.querySelectorAll(".dropdown-trigger"), {
        coverTrigger: false, constrainWidth: false, alignment: "right"
    });
}

function intiTooltiped(source) {
    M.Tooltip.init(source.querySelectorAll(".tooltiped"), { position: "top" });
}

function setTabs(prefix, tabDefs, onSelect, curTab) {
    const tabsId = prefix + "tabs";
    const tops = ul(tabsId, "tabs");
    const content = [tops];
    tabDefs.forEach(t => {
        const id = prefix + t.id;
        tops.append(li(a(t.label, null, null, "#" + id), "tab"));
        content.push(div(id));
    });
    setContent(content);
    const tabs = M.Tabs.init(byId(tabsId), { onShow: (elm) => onSelect(elm.id) });
    tabs.select(curTab ? curTab : prefix + tabDefs[0].id);
}

function userListRow(user, app) {
    const row = tr("tr-user-" + user.userId);
    row.append(
        td(user.userId),
        td(user.username, user.disabled ? "person_off" : "person"),
        td(user.displayName),
        td(user.admin ? 'admin' : 'user'),
        user.disabled ? td("disabled", "block") : td("active", "check_circle_outline"),
        actionTd("act-user-" + user.userId, user.disabled
            ? [
                a('Enable', () => app.setUserEnabled(user, true), "check_circle_outline"),
                a('Delete', () => app.deleteUser(user), "delete_outline")
            ]
            : [
                a('Reset Password', () => app.resetUserPassword(user), "lock_reset"),
                a('Disable', () => app.setUserEnabled(user, false), "block")
            ])
    );
    if (user.disabled) {
        row.classList.add("inactive");
    }
    return row;
}

function deviceListRow(device) {
    const row = tr("tr-device-" + device.deviceId);
    row.append(
        td(device.deviceId),
        td(device.identifier),
        td(device.ipAddresses.map(ipa => ipa.ipAddress).join(", ")),
        td(device.protocol == "LOCAL" ? "" : device.protocol)
    );
    if (device.state == 'ONLINE') {
        row.append(td("online", "check_circle_outline"));
    } else if (device.protocol == "LOCAL") {
        row.append(td(""));
    } else {
        row.append(td("offline", "block"));
        row.classList.add("inactive");
    }
    return row;
}

function accountListRow(acc, app) {
    const row = tr("tr-account-" + acc.accountId);
    row.append(td(acc.accountId), td(acc.username + " @ " + acc.deviceIdentifier));
    const actions = [];
    if (acc.lockState != "LOCKED" && acc.state == "VALID") {
        actions.push(a("Browse", () => app.browseAccount(acc.accountId), "outbound"));
    }
    if (acc.lockState == "LOCKED") {
        row.append(td("Locked", "lock"));
        actions.push(a("Unlock", () => app.unlockAccount(acc), "lock_open"));
    } else if (acc.lockState == "UNLOCKED") {
        row.append(td("Unlocked", "lock_open"));
        actions.push(a("Lock", () => app.lockAccount(acc), "lock"));
    } else {
        row.append(td("", "no_encryption"))
    }
    if (acc.state == "VALID") {
        row.append(td("Valid", "check_circle_outline"));
    } else if (acc.state == "INVALID") {
        row.append(td("Invalid", "block"));
    } else {
        row.append(td("Unknown", "help_outline"));
    }
    actions.push(
        a("Edit", () => app.editAccount(acc), "edit"),
        a("Delete", () => app.deleteAccount(acc), "delete")
    );
    row.append(actionTd("act-acc-" + acc.accountId, actions));
    return row;
}

function shareListRow(share, app) {
    const row = tr("tr-share-" + share.shareId);
    const actions = [];
    const name = share.name + " @ " + share.deviceIdentifier;
    if (share.file) {
        // TODO file icon and actions depending on type
        row.append(td(name, "file_present"));
    } else {
        row.append(td(a(name, () => app.browseShare(share.shareId, ""), "folder_special")));
    }
    row.append(actionTd("act-share-" + share.shareId, shareActions(share, app)));
    return row;
}

function manageShareListRow(share, app) {
    const row = tr("tr-res-share-" + share.shareId);
    row.append(
        td(share.shareId),
        td(share.name, share.file ? "star" : "folder_special"),
        td(share.accountUsername + " @ " + share.deviceIdentifier, "account_box"),
        td(share.path),
        td(share.shareType),
        actionTd("act-res-share-" + share.shareId, shareActions(share, app))
    );
    return row;
}

function shareActions(share, app) {
    const actions = [];
    if (share.file) {
        // TODO
    } else {
        actions.push(a("Browse", () => app.browseShare(share.shareId), "outbound"));
    }
    if (share.accountId) {
        actions.push(
            a("Edit", () => app.editShare(share), "edit"),
            a("Delete", () => app.deleteShare(share.shareId), "delete"));
    }
    return actions;
}

function bookmarkListRow(bookmark, app) {
    const row = tr("tr-bkm-" + bookmark.bookmarkId);
    if (bookmark.file) {
        // TODO file icon and actions depending on type
        row.append(td(extName(bookmark), "bookmark"));
    } else {
        row.append(td(a(extName(bookmark), () => app.browseBookmark(bookmark.bookmarkId), "bookmark")));
    }
    row.append(actionTd("act-bkm-" + bookmark.bookmarkId, bookmarkActions(bookmark, app)))
    return row;
}

function manageBookmarkListRow(bookmark, app) {
    const row = tr("tr-mg-bkm-" + bookmark.bookmarkId);
    row.append(
        td(bookmark.bookmarkId),
        td(bookmark.name, bookmark.file ? "bookmark_outline" : "bookmark"),
        bookmark.accountId
            ? td(bookmark.accountUsername + " @ " + bookmark.deviceIdentifier, "account_box")
            : td(bookmark.shareName + " @ " + bookmark.deviceIdentifier, "folder_special"),
        td(bookmark.path),
        actionTd("act-mg-bkm-" + bookmark.bookmarkId, bookmarkActions(bookmark, app))
    );
    return row;
}

function bookmarkActions(bookmark, app) {
    const actions = [];
    if (bookmark.file) {
        // TODO add file actions
    } else {
        actions.push(a("Browse", () => app.browseBookmark(bookmark.bookmarkId), "outbound"));
    }
    actions.push(
        a("Edit", () => app.editBookmark(bookmark), "edit"),
        a("Delete", () => app.deleteBookmark(bookmark.bookmarkId), "delete")
    );
    return actions;
}

function navBreadcrumbs(refAction, path, helper) {
    const bcs = [];
    if (refAction) {
        bcs.push(a("", refAction, "list"));
    }
    if (helper.browseAccountAction) {
        bcs.push(a("", helper.browseAccountAction, "account_box"));
    }
    if (helper.browseShareAction) {
        bcs.push(a("", helper.browseShareAction, "folder_special"));
    }
    var topIcon = "bookmark";
    if (helper.topType === "account") {
        topIcon = "account_box";
    } else if (helper.topType === "share") {
        topIcon = "folder_special";
    }
    bcs.push(a(extName(helper.topResource()), () => helper.goto(""), topIcon))
    if (path) {
        var curPath = "";
        for (const pathItem of path.split("/")) {
            if (pathItem) {
                curPath += "/" + pathItem;
                const linkPath = curPath;
                bcs.push(curPath === path
                    ? elmWithIcon("span", pathItem, "navigate_next")
                    : a(pathItem, () => helper.goto(linkPath), "navigate_next")
                );
            }
        }
    }
    return bcs;
}

function navSubdirRow(dir, helper) {
    const row = tr("nav-dir-" + dir.fileId);
    row.append(
        td(a(dir.name, () => helper.goto(dir.path), "folder")),
        actionTd("act-dir-" + dir.fileId, navActions(dir, helper), navButtons(dir, helper)));
    return row;
}

function navFileRow(file, helper) {
    const row = tr("nav-file-" + file.fileId);
    row.append(
        td(file.name),
        td(timestamp(file.modified)),
        td(fileSize(file.size)),
        actionTd("act-file-" + file.fileId, navActions(file, helper), navButtons(file, helper))
    );
    return row;
}

function navActions(file, helper) {
    const actions = [];
    if (file.file) {
        actions.push(a("Download", () => helper.download(file.path), "download"));
    }
    if (helper.canShare) {
        if (file.shareId) {
            actions.push(
                a("Edit share", () => helper.editShare(file), "star"),
                a("Stop share", () => helper.stopShare(file), "star_outline"));
        } else {
            actions.push(a("Share", () => helper.editShare(file), "star"));
        }
    }
    if (helper.canBookmark) {
        if (file.bookmarkId) {
            actions.push(
                a("Edit bookmark", () => helper.editBookmark(file), "bookmark"),
                a("Delete bookmark", () => helper.deleteBookmark(file), "bookmark_border"));
        } else {
            actions.push(a("Bookmark", () => helper.editBookmark(file), "bookmark"));
        }
    }
    return actions;
}

function navButtons(file, helper) {
    const buttons = [];
    if (helper.canShare && file.shareId) {
        buttons.push(a("", () => helper.editShare(file), "star"))
    }
    if (helper.canBookmark && file.bookmarkId) {
        buttons.push(a("", () => helper.editBookmark(file), "bookmark"))
    }
    return buttons;
}

function sorter(sortBy, asc) {
    if (sortBy === "size") {
        return asc
            ? (a, b) => parseInt(a.size) - parseInt(b.size)
            : (a, b) => parseInt(b.size) - parseInt(a.size)
    }
    if (sortBy === "modified") {
        return asc
            ? (a, b) => parseInt(a.modified) - parseInt(b.modified)
            : (a, b) => parseInt(b.modified) - parseInt(a.modified)
    }
    return asc
        ? (a, b) => a.name.localeCompare(b.name)
        : (a, b) => b.name.localeCompare(a.name);
}

function table(items, rowBuilder, headers) {
    const table = document.createElement("table");
    if (headers) {
        table.append(thead(headers));
    }
    const tbody = document.createElement("tbody");
    items.forEach(item => tbody.append(rowBuilder(item)));
    table.append(tbody);
    addClasses(table, "highlight");
    return table;
}

function thead(headers) {
    const thead = document.createElement("thead");
    const row = document.createElement("tr");
    appendChildren(row, headers.map(h => elmWithContent("th", h)))
    thead.append(row);
    return thead;
}

function fromTemplate(templateId) {
    return byId(templateId).content.cloneNode(true);
}

function actionTd(id, actions, buttons) {
    const td = document.createElement('td');
    td.classList.add("actions");
    if (buttons) {
        buttons.forEach(b => td.append(b));
    }
    if (actions) {
        actionDropDown(id, actions).forEach(dd => td.append(dd));
    }
    return td;
}

function actionDropDown(id, actions) {
    if (!actions || actions.length < 1) {
        return [];
    }
    const trigger = a(null, null, "more_vert", null, ["dropdown-trigger"]);
    trigger.setAttribute("data-target", id);
    const dropdown = ul(id, "dropdown-content", actions.map(a => li(a)));
    return [trigger, dropdown];
}

function fixedBtn(id, tooltip, iconId, action) {
    //todo tooltip
    const btn = a("", action, iconId, null, ["btn-floating", "btn-large", "tooltiped"]);
    btn.setAttribute("data-tooltip", tooltip);
    return div(id, "fixed-action-btn", [btn]);
}

function enumerateDirFiles(dir) {
    dir.fileId = -1;
    if (dir.subDirs && dir.subDirs.length > 0) {
        dir.subDirs.forEach(d => d.fileId = nextId());
    }
    if (dir.files && dir.files.length > 0) {
        dir.files.forEach(f => f.fileId = nextId());
    }
    return dir;
}

function tr(id) {
    return elmx("tr", id);
}

function td(text, iconId, classes) {
    return elmWithIcon('td', text, iconId, classes);
}

function a(text, onclick, iconId, href, classes) {
    const a = elmWithIcon('a', text, iconId);
    if (onclick) {
        a.onclick = onclick;
    }
    a.href = href ? href : "#";
    addClasses(a, classes);
    return a;
}

function ul(id, classes, items) {
    const ul = elmx("ul", id, classes);
    appendChildren(ul, items);
    return ul;
}

function h2(text) {
    return elmWithContent("h2", text);
}

function li(inner, classes) {
    return elmWithContent("li", inner, classes);
}

function div(id, classes, children) {
    const div = elmx("div", id, classes);
    appendChildren(div, children);
    return div;
}

function elmx(tag, id, classes) {
    const elm = document.createElement(tag);
    elm.id = id;
    addClasses(elm, classes);
    return elm;
}

function elmWithContent(tag, inner, classes) {
    const elm = document.createElement(tag);
    elm.append(inner);
    addClasses(elm, classes);
    return elm;
}

function elmWithIcon(tag, inner, iconId, classes) {
    const elm = document.createElement(tag);
    if (iconId) {
        elm.append(icon(iconId));
    }
    if (inner) {
        elm.append(inner);
    }
    addClasses(elm, classes);
    return elm;
}

function addClasses(elm, classes) {
    if (classes) {
        if (Array.isArray(classes)) {
            classes.forEach(c => elm.classList.add(c));
        } else {
            elm.classList.add(classes);
        }
    }
}

function appendChildren(elm, children) {
    if (children) {
        children.forEach(c => elm.append(c));
    }
}

function icon(iconId, classes) {
    const icon = document.createElement("i");
    icon.append(iconId);
    icon.classList.add("material-icons");
    addClasses(icon, classes);
    return icon;
}

function setContent(newContent, containerId) {
    const container = byId(containerId ? containerId : 'content');
    if (Array.isArray(newContent)) {
        container.innerHTML = "";
        newContent.forEach(nc => container.append(nc));
    } else {
        container.replaceChildren(newContent);
    }
    intiDropdDowns(container);
    intiTooltiped(container);
}

function replaceById(elm) {
    const cur = byId(elm.id);
    if (cur) {
        cur.replaceWith(elm);
        intiDropdDowns(byId(elm.id));
    }
}

function setVisible(id, isVisible) {
    addRemoveClass(id, "hide", !isVisible);
}

function setActive(id, isActive) {
    addRemoveClass(id, "active", isActive);
}

function addRemoveClass(id, cls, condition) {
    if (condition) {
        byId(id).classList.add(cls);
    } else {
        byId(id).classList.remove(cls);
    }
}

function extName(item) {
    return (item.username ? item.username : item.name) + " @ " + item.deviceIdentifier;
}

function fileSize(value) {
    if (value < 1024) {
        return value + "b";
    }
    if (value < 1048576) {
        return (value / 1024).toFixed(2) + "K";
    }
    if (value < 1073741824) {
        return (value / 1048576).toFixed(2) + "M";
    }
    return (value / 1073741824).toFixed(2) + "G";
}

function timestamp(value) {
    return new Date(value).toISOString();
}

export function reportDiscoveryStatus(status) {
    const message = "<p>Discovery completed.<br /><b>{0} Devices</b> discovered.<br/>Start time: {1}<br/>End time: {2}</p>"
        .replace("{0}", status.devicesDiscovered)
        .replace("{1}", new Date(status.startTime).toLocaleString())
        .replace("{2}", new Date(status.endTime).toLocaleString());
    M.toast({ html: message, classes: 'teal darken-1', displayLength: 10000 });
}

function modalFocusFirst(elm) {
    var input = elm.querySelector("input");
    if (input != null) {
        input.focus();
    }
}

function onEnterClickButton(evt, buttonId) {
    if (evt.key == "Enter") {
        byId(buttonId).click();
    }
}