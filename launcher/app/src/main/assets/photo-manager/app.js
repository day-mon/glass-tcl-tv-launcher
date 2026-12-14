const configForm = document.querySelector("#configForm");
const connectionPanel = document.querySelector("#connectionPanel");
const connectionState = document.querySelector("#connectionState");
const librarySection = document.querySelector("#librarySection");
const albumsRoot = document.querySelector("#albums");
const albumNameInput = document.querySelector("#albumName");
const fileInput = document.querySelector("#fileInput");
const dropzone = document.querySelector("#dropzone");
const uploadButton = document.querySelector("#uploadButton");
const queue = document.querySelector("#queue");
const notice = document.querySelector("#notice");

let selectedFiles = [];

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
    notice.textContent = message;
    notice.className = `notice ${type}`.trim();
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
        actionButton("Rename", () => renameAlbum(album)),
        actionButton("Delete", () => deleteAlbum(album), "danger"),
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
        actionButton("Remove", () => deletePhoto(album, photo), "danger"),
    );
    root.append(image, body);
    return root;
}

function actionButton(label, onClick, className = "") {
    const button = element("button", className, label);
    button.type = "button";
    button.addEventListener("click", onClick);
    return button;
}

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

function chooseFiles(files) {
    selectedFiles = Array.from(files);
    queue.replaceChildren(
        ...selectedFiles.map((file) => element("div", "queue-item", file.name)),
    );
    uploadButton.disabled = selectedFiles.length === 0 || !albumNameInput.value.trim();
}

fileInput.addEventListener("change", () => chooseFiles(fileInput.files));
albumNameInput.addEventListener("input", () => {
    uploadButton.disabled = selectedFiles.length === 0 || !albumNameInput.value.trim();
});

dropzone.addEventListener("click", () => fileInput.click());
dropzone.addEventListener("keydown", (event) => {
    if (event.key !== "Enter" && event.key !== " ") return;
    event.preventDefault();
    fileInput.click();
});
dropzone.addEventListener("dragover", (event) => {
    event.preventDefault();
    dropzone.classList.add("dragging");
});
dropzone.addEventListener("dragleave", () => dropzone.classList.remove("dragging"));
dropzone.addEventListener("drop", (event) => {
    event.preventDefault();
    dropzone.classList.remove("dragging");
    chooseFiles(event.dataTransfer.files);
});

uploadButton.addEventListener("click", async () => {
    const album = albumNameInput.value.trim();
    if (!album || selectedFiles.length === 0) return;

    uploadButton.disabled = true;
    try {
        for (const [index, file] of selectedFiles.entries()) {
            showNotice(`Uploading ${index + 1} of ${selectedFiles.length}: ${file.name}`);
            const body = new FormData();
            body.append("album", album);
            body.append("file", file, file.name);
            await request("/api/upload", { method: "POST", body });
        }
        showNotice(`Published ${selectedFiles.length} photos to ${album}`, "success");
    } catch (error) {
        showNotice(error.message, "error");
    } finally {
        selectedFiles = [];
        fileInput.value = "";
        queue.replaceChildren();
        uploadButton.disabled = true;
        await loadLibrary();
    }
});

loadConfig().catch((error) => showNotice(error.message, "error"));
