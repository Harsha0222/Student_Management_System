(function () {
  let csrfToken = "";
  let editingId = null;

  const currentUserEl = document.getElementById("currentUser");
  const logoutBtn = document.getElementById("logoutBtn");
  const statusBox = document.getElementById("statusBox");

  const formCard = document.getElementById("formCard");
  const formTitle = document.getElementById("formTitle");
  const studentForm = document.getElementById("studentForm");
  const studentIdInput = document.getElementById("studentId");
  const nameInput = document.getElementById("nameInput");
  const ageInput = document.getElementById("ageInput");
  const emailInput = document.getElementById("emailInput");
  const courseInput = document.getElementById("courseInput");
  const submitBtn = document.getElementById("submitBtn");
  const cancelBtn = document.getElementById("cancelBtn");

  const searchForm = document.getElementById("searchForm");
  const searchInput = document.getElementById("searchInput");
  const showAllBtn = document.getElementById("showAllBtn");
  const recordCount = document.getElementById("recordCount");
  const studentsBody = document.getElementById("studentsBody");

  function showStatus(message, isError) {
    statusBox.textContent = message;
    statusBox.className = "alert " + (isError ? "alert-error" : "alert-success");
  }

  function clearStatus() {
    statusBox.className = "alert hidden";
    statusBox.textContent = "";
  }

  async function apiFetch(url, options) {
    const opts = options || {};
    opts.headers = opts.headers || {};
    if (opts.method && opts.method !== "GET" && csrfToken) {
      opts.headers["X-CSRF-Token"] = csrfToken;
    }

    const res = await fetch(url, opts);
    if (res.status === 401) {
      window.location.href = "/login.html";
      return null;
    }
    const data = await res.json();
    if (!res.ok) {
      throw new Error(data.error || "Request failed.");
    }
    return data;
  }

  function resetForm() {
    editingId = null;
    studentIdInput.value = "";
    studentForm.reset();
    formCard.classList.remove("editing");
    formTitle.textContent = "Add Student";
    submitBtn.textContent = "Add Student";
    submitBtn.className = "btn btn-primary";
    cancelBtn.classList.add("hidden");
  }

  function startEdit(student) {
    clearStatus();
    editingId = student.id;
    studentIdInput.value = String(student.id);
    nameInput.value = student.name;
    ageInput.value = String(student.age);
    emailInput.value = student.email;
    courseInput.value = student.course;

    formCard.classList.add("editing");
    formTitle.textContent = "Update Student (ID: " + student.id + ")";
    submitBtn.textContent = "Update Student";
    submitBtn.className = "btn btn-warning";
    cancelBtn.classList.remove("hidden");
    renderRows(lastLoadedStudents);
    nameInput.focus();
  }

  let lastLoadedStudents = [];

  function renderRows(students) {
    lastLoadedStudents = students;
    studentsBody.innerHTML = "";
    recordCount.textContent = students.length + " student(s)";

    if (students.length === 0) {
      const tr = document.createElement("tr");
      const td = document.createElement("td");
      td.colSpan = 6;
      td.className = "empty-cell";
      td.textContent = "No student records found.";
      tr.appendChild(td);
      studentsBody.appendChild(tr);
      return;
    }

    students.forEach(function (student) {
      const tr = document.createElement("tr");
      if (editingId === student.id) {
        tr.className = "selected";
      }

      [student.id, student.name, student.age, student.email, student.course].forEach(function (val) {
        const td = document.createElement("td");
        td.textContent = String(val);
        tr.appendChild(td);
      });

      const actionTd = document.createElement("td");
      actionTd.className = "actions";

      const editBtn = document.createElement("button");
      editBtn.type = "button";
      editBtn.className = "btn btn-edit";
      editBtn.textContent = editingId === student.id ? "Editing..." : "Edit";
      editBtn.addEventListener("click", function () {
        startEdit(student);
      });

      const deleteBtn = document.createElement("button");
      deleteBtn.type = "button";
      deleteBtn.className = "btn btn-delete";
      deleteBtn.textContent = "Delete";
      deleteBtn.addEventListener("click", function () {
        handleDelete(student);
      });

      actionTd.appendChild(editBtn);
      actionTd.appendChild(deleteBtn);
      tr.appendChild(actionTd);
      studentsBody.appendChild(tr);
    });
  }

  async function loadStudents(query) {
    try {
      const url = query
        ? "/api/students?q=" + encodeURIComponent(query)
        : "/api/students";
      const students = await apiFetch(url, { method: "GET" });
      if (students) {
        renderRows(students);
      }
    } catch (err) {
      showStatus(err.message, true);
    }
  }

  async function handleDelete(student) {
    const ok = window.confirm("Delete student \"" + student.name + "\" (ID: " + student.id + ")?");
    if (!ok) {
      return;
    }

    try {
      await apiFetch("/api/students/" + student.id, { method: "DELETE" });
      if (editingId === student.id) {
        resetForm();
      }
      showStatus("Deleted student ID: " + student.id, false);
      await loadStudents(searchInput.value.trim());
    } catch (err) {
      showStatus(err.message, true);
    }
  }

  studentForm.addEventListener("submit", async function (event) {
    event.preventDefault();
    const payload = {
      name: nameInput.value.trim(),
      age: Number(ageInput.value),
      email: emailInput.value.trim(),
      course: courseInput.value.trim()
    };

    try {
      if (editingId) {
        await apiFetch("/api/students/" + editingId, {
          method: "PUT",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload)
        });
        showStatus("Student ID " + editingId + " updated successfully.", false);
        resetForm();
      } else {
        const created = await apiFetch("/api/students", {
          method: "POST",
          headers: { "Content-Type": "application/json" },
          body: JSON.stringify(payload)
        });
        showStatus("Student added with ID: " + created.id, false);
        studentForm.reset();
      }
      await loadStudents(searchInput.value.trim());
    } catch (err) {
      showStatus(err.message, true);
    }
  });

  cancelBtn.addEventListener("click", function () {
    resetForm();
    renderRows(lastLoadedStudents);
  });

  searchForm.addEventListener("submit", function (event) {
    event.preventDefault();
    clearStatus();
    loadStudents(searchInput.value.trim());
  });

  showAllBtn.addEventListener("click", function () {
    searchInput.value = "";
    clearStatus();
    loadStudents("");
  });

  logoutBtn.addEventListener("click", async function () {
    try {
      await apiFetch("/api/logout", { method: "POST" });
    } catch (err) {
      // Redirect to logout page even if session already expired
    }
    window.location.href = "/logout.html";
  });

  async function init() {
    try {
      const me = await apiFetch("/api/me", { method: "GET" });
      if (!me) return;
      csrfToken = me.csrfToken;
      currentUserEl.textContent = "User: " + me.username;
      await loadStudents("");
    } catch (err) {
      window.location.href = "/login.html";
    }
  }

  init();
})();
