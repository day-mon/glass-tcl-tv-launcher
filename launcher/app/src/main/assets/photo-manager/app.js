const configForm = document.querySelector("#configForm");
const connectionPanel = document.querySelector("#connectionPanel");
const connectionState = document.querySelector("#connectionState");
const librarySection = document.querySelector("#librarySection");
const albumsRoot = document.querySelector("#albums");
const albumNameInput = document.querySelector("#albumName");
const fileInput = document.querySelector("#fileInput");
const dropzone = document.querySelector("#dropzone");
const uploadButton = document.querySelector("#uploadButton");
const uploadForm = document.querySelector("#uploadForm");
const uploadProgress = document.querySelector("#uploadProgress");
const uploadProgressText = document.querySelector("#uploadProgressText");
const queue = document.querySelector("#queue");

htmx.config.allowEval = false;
htmx.config.responseTargetUnsetsError = false;
let selectedFiles = [];
let attemptedFiles = [];
let uploadInProgress = false;

async function request(path, options = {}) {
    const response = await fetch(path, options);
    const data = await response.json().catch(() => ({ message: "Unexpected server response" }));
    if (!response.ok) throw new Error(data.message || `Request failed (${response.status})`);
    return data;
}

function postForm(path, fields) {
    return request(path, {
        method: "POST",
        headers: { "Content-Type": "application/x-www-form-urlencoded" },
        body: new URLSearchParams(fields),
    });
}

function showNotice(message, type = "") {
    // htmx out-of-band swaps replace this element, so never retain a stale reference.
    const notice = document.querySelector("#notice");
    notice.className = "notice";
    notice.replaceChildren(element("span", type ? `${type}-text` : "", message));
}

function element(tag, className, text) {
    const node = document.createElement(tag);
    if (className) node.className = className;
    if (text !== undefined) node.textContent = text;
    return node;
}

async function loadConfig() {
    const config = await request("/api/config");
    connectionState.textContent = config.configured ? "B2 connected" : "Not connected";
    connectionState.classList.toggle("connected", config.configured);
    connectionPanel.open = !config.configured;
    librarySection.hidden = !config.configured;

    for (const name of ["endpoint", "bucket", "prefix", "readKeyId", "managerKeyId"]) {
        const input = configForm.elements[name];
        if (config[name]) input.value = config[name];
    }
    configForm.elements.readKeySecret.required = !config.configured;

    if (config.configured) await loadLibrary();
}

async function loadLibrary() {
    const manifest = await request("/api/library");
    renderLibrary(manifest);
}

function renderLibrary(manifest) {
    const albums = manifest.albums || [];
    const photoCount = albums.reduce((total, album) => total + album.photos.length, 0);
    document.querySelector("#photoCount").textContent = `${photoCount} photos`;
    document.querySelector("#emptyLibrary").hidden = albums.length > 0;

    const configUrl = document.querySelector("#manifestUrl");
    configUrl.textContent = "Published to B2";
    configUrl.title = albums.length ? "The TV reads this library automatically" : "";

    albumsRoot.replaceChildren(...albums.map(renderAlbum));
}

function renderAlbum(album) {
    const root = element("article", "album");
    const header = element("div", "album-header");
    const title = element("div");
    title.append(
        element("h3", "", album.label),
        element("span", "muted", `${album.photos.length} photos`),
    );

    const actions = element("div", "album-actions");
    actions.append(
        actionButton("Rename", "rename", "", album),
        actionButton("Delete", "delete-album", "danger", album),
    );
    header.append(title, actions);

    const photos = element("div", "photo-grid");
    photos.append(...album.photos.map((photo) => renderPhoto(album, photo)));
    root.append(header, photos);
    return root;
}

function renderPhoto(album, photo) {
    const root = element("div", "photo");
    const image = document.createElement("img");
    image.src = `/api/photo?key=${encodeURIComponent(photo.key)}`;
    image.alt = photo.label;
    image.loading = "lazy";

    const body = element("div", "photo-body");
    body.append(
        element("span", "photo-name", photo.label),
        actionButton("Remove", "delete-photo", "danger", album, photo),
    );
    root.append(image, body);
    return root;
}

function actionButton(label, action, className, album, photo) {
    const button = element("button", className, label);
    button.type = "button";
    button.dataset.action = action;
    button.dataset.album = album.id;
    button.dataset.albumLabel = album.label;
    if (photo) {
        button.dataset.photo = photo.id;
        button.dataset.photoLabel = photo.label;
    }
    return button;
}

albumsRoot.addEventListener("click", (event) => {
    const button = event.target.closest("button[data-action]");
    if (!button) return;
    const album = { id: button.dataset.album, label: button.dataset.albumLabel };
    const photo = { id: button.dataset.photo, label: button.dataset.photoLabel };
    if (button.dataset.action === "rename") renameAlbum(album);
    if (button.dataset.action === "delete-album") deleteAlbum(album);
    if (button.dataset.action === "delete-photo") deletePhoto(album, photo);
});

async function renameAlbum(album) {
    const label = prompt("Album name", album.label);
    if (!label || label.trim() === album.label) return;
    await runAction(`Renaming ${album.label}…`, () =>
        postForm("/api/album/rename", { id: album.id, label: label.trim() }),
    );
}

async function deleteAlbum(album) {
    if (!confirm(`Delete “${album.label}” and its published photos?`)) return;
    await runAction(`Deleting ${album.label}…`, () =>
        postForm("/api/album/delete", { id: album.id }),
    );
}

async function deletePhoto(album, photo) {
    if (!confirm(`Remove “${photo.label}” from ${album.label}?`)) return;
    await runAction(`Removing ${photo.label}…`, () =>
        postForm("/api/photo/delete", { album: album.id, photo: photo.id }),
    );
}

async function runAction(message, action) {
    showNotice(message);
    try {
        await action();
        await loadLibrary();
        showNotice("Library updated", "success");
    } catch (error) {
        showNotice(error.message, "error");
    }
}

configForm.addEventListener("submit", async (event) => {
    event.preventDefault();
    const button = configForm.querySelector("button[type=submit]");
    button.disabled = true;
    button.textContent = "Checking B2…";
    showNotice("Verifying bucket access…");

    try {
        await postForm("/api/config", Object.fromEntries(new FormData(configForm)));
        configForm.elements.readKeySecret.value = "";
        configForm.elements.managerKeySecret.value = "";
        await loadConfig();
        showNotice("B2 connected. Your TV will use this library.", "success");
    } catch (error) {
        showNotice(error.message, "error");
    } finally {
        button.disabled = false;
        button.textContent = "Connect and verify";
    }
});

function updateUploadButton() {
    const count = selectedFiles.length;
    uploadButton.disabled = uploadInProgress || count === 0 || !albumNameInput.value.trim();
    uploadButton.textContent = uploadInProgress
        ? "Uploading…"
        : count > 0
            ? `Upload ${count} photo${count === 1 ? "" : "s"}`
            : "Upload photos";
}

function chooseFiles(files, updateInput = false) {
    if (uploadInProgress) return;
    if (updateInput) fileInput.files = files;
    selectedFiles = Array.from(files);
    renderQueue();
    updateUploadButton();
    if (selectedFiles.length > 0) {
        showNotice(`${selectedFiles.length} selected. Tap “${uploadButton.textContent}” to publish.`);
    }
}

function renderQueue() {
    queue.replaceChildren(
        ...selectedFiles.map((file) => {
            const size = file.size < 1024 * 1024
                ? `${Math.max(1, Math.round(file.size / 1024))} KB`
                : `${(file.size / (1024 * 1024)).toFixed(1)} MB`;
            return element("div", "queue-item", `${file.name} · ${size}`);
        }),
    );
}

function setUploading(uploading) {
    uploadInProgress = uploading;
    fileInput.disabled = uploading;
    albumNameInput.readOnly = uploading;
    dropzone.classList.toggle("uploading", uploading);
    dropzone.setAttribute("aria-disabled", String(uploading));
    if (uploading) {
        uploadProgress.value = 0;
        uploadProgressText.textContent = `Uploading ${selectedFiles.length} photo${selectedFiles.length === 1 ? "" : "s"}…`;
    }
    updateUploadButton();
}

function resetSelection() {
    selectedFiles = [];
    fileInput.value = "";
    queue.replaceChildren();
    updateUploadButton();
}

document.body.addEventListener("glasshome:upload-retain-failed", (event) => {
    const indexes = event.detail.indexes || [];
    const failedFiles = indexes.map((index) => attemptedFiles[index]).filter(Boolean);
    attemptedFiles = [];
    if (failedFiles.length === 0) {
        resetSelection();
        return;
    }

    const transfer = new DataTransfer();
    failedFiles.forEach((file) => transfer.items.add(file));
    fileInput.files = transfer.files;
    selectedFiles = failedFiles;
    renderQueue();
    updateUploadButton();
});

fileInput.addEventListener("change", () => chooseFiles(fileInput.files));
albumNameInput.addEventListener("input", updateUploadButton);

dropzone.addEventListener("click", (event) => {
    if (event.target === fileInput || uploadInProgress) return;
    fileInput.click();
});
dropzone.addEventListener("keydown", (event) => {
    if ((event.key !== "Enter" && event.key !== " ") || uploadInProgress) return;
    event.preventDefault();
    fileInput.click();
});
dropzone.addEventListener("dragover", (event) => {
    event.preventDefault();
    if (!uploadInProgress) dropzone.classList.add("dragging");
});
dropzone.addEventListener("dragleave", () => dropzone.classList.remove("dragging"));
dropzone.addEventListener("drop", (event) => {
    event.preventDefault();
    dropzone.classList.remove("dragging");
    if (!uploadInProgress) chooseFiles(event.dataTransfer.files, true);
});

uploadForm.addEventListener("submit", (event) => {
    if (uploadInProgress) event.preventDefault();
});

uploadForm.addEventListener("htmx:beforeRequest", (event) => {
    const album = albumNameInput.value.trim();
    if (uploadInProgress || !album || selectedFiles.length === 0) {
        event.preventDefault();
        return;
    }
    attemptedFiles = [...selectedFiles];
    setUploading(true);
    showNotice(`Uploading ${selectedFiles.length} photo${selectedFiles.length === 1 ? "" : "s"} to ${album}…`);
});

htmx.on("#uploadForm", "htmx:xhr:progress", (event) => {
    const { loaded, total } = event.detail;
    if (!total) return;
    const percent = Math.min(100, Math.round((loaded / total) * 100));
    uploadProgress.value = percent;
    uploadProgressText.textContent = `${percent}% · uploading ${selectedFiles.length} photo${selectedFiles.length === 1 ? "" : "s"}`;
});

uploadForm.addEventListener("htmx:afterRequest", async (event) => {
    const { successful, xhr } = event.detail;
    setUploading(false);
    if (successful) return;

    if (xhr.status === 0) {
        showNotice("Network error. Your selection is still here; try again.", "error");
    }
    await loadLibrary().catch(() => {});
});

loadConfig().catch((error) => showNotice(error.message, "error"));
