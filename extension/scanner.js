// Executed on demand in Chrome's isolated world, in the top-level document only.
(() => {
  const scalarTypes = new Map([
    ["text", "TEXT"],
    ["search", "TEXT"],
    ["tel", "TEXT"],
    ["email", "EMAIL"],
    ["url", "URL"],
    ["number", "NUMBER"],
    ["date", "DATE"],
    ["datetime-local", "DATETIME"],
  ]);
  const records = new Map();
  const scanId = crypto.randomUUID();
  const limit = (text, size) => (text ?? "").trim().slice(0, size) || null;
  const labelText = (element) =>
    Array.from(element.labels ?? [], (label) => label.textContent.trim())
      .filter(Boolean)
      .join(" ");
  const ariaText = (element) =>
    element.getAttribute("aria-label") ||
    (element.getAttribute("aria-labelledby") ?? "")
      .split(/\s+/)
      .map((id) => document.getElementById(id)?.textContent ?? "")
      .join(" ")
      .trim();
  const legend = (element) =>
    element
      .closest("fieldset")
      ?.querySelector(":scope > legend")
      ?.textContent.trim() ?? "";
  const visible = (element) =>
    element.isConnected &&
    element.getClientRects().length > 0 &&
    getComputedStyle(element).visibility === "visible";
  // This is a narrow client-side safety guard, not a replacement for backend policy rules.
  const sensitive = (element) =>
    element.type === "password" ||
    (element.autocomplete ?? "")
      .split(/\s+/)
      .some(
        (token) =>
          ["current-password", "new-password", "one-time-code"].includes(
            token,
          ) || token.startsWith("cc-"),
      );
  const usable = (element) =>
    visible(element) &&
    !element.matches(":disabled") &&
    !element.readOnly &&
    !sensitive(element);
  const placeholder = (option) =>
    option.value === "" ||
    /^(?:-+\s*)?(?:please\s+)?select(?:\s+(?:an?|one|option))?(?:\s*-+)?$/i.test(
      option.textContent.trim(),
    );
  function optionInfo(option, position) {
    return {
      position,
      label: option.textContent.trim() || option.value,
      submittedValue: option.value,
      disabled: option.matches(":disabled"),
      placeholder: placeholder(option),
    };
  }
  function choices(elements, type) {
    if (type === "SELECT") return Array.from(elements[0].options, optionInfo);
    if (type === "RADIO_GROUP" || type === "CHECKBOX_GROUP")
      return elements.map((element, position) => ({
        position,
        label: labelText(element) || ariaText(element) || element.value,
        submittedValue: element.value,
        disabled: !usable(element),
        placeholder: false,
      }));
    return [];
  }
  function currentValues(elements, type) {
    const first = elements[0];
    if (type === "SELECT")
      return Array.from(first.selectedOptions)
        .filter(
          (option) => !placeholder(option) && !option.matches(":disabled"),
        )
        .map((option) => option.value);
    if (type === "RADIO_GROUP" || type === "CHECKBOX_GROUP")
      return elements
        .filter((element) => element.checked && usable(element))
        .map((element) => element.value);
    if (type === "CHECKBOX") return [String(first.checked)];
    return first.value.trim() ? [first.value] : [];
  }
  function describe(elements, type, index) {
    const first = elements[0],
      group = type === "RADIO_GROUP" || type === "CHECKBOX_GROUP";
    const options = choices(elements, type),
      values = currentValues(elements, type);
    // Do not truncate submitted values or silently remove available choices.
    if (
      options.length > 100 ||
      options.some(
        (option) =>
          !option.label ||
          option.label.length > 1000 ||
          option.submittedValue.length > 1000,
      ) ||
      values.length > 20 ||
      values.some((value) => value.length > 2000)
    )
      return null;
    return {
      clientFieldId: `field-${index}`,
      pageOrigin: location.origin,
      pageTitle: limit(document.title, 500),
      fieldContext: limit(legend(first), 5000),
      label: limit(
        group
          ? legend(first) || ariaText(first) || first.name
          : labelText(first),
        1000,
      ),
      ariaLabel: limit(group ? null : ariaText(first), 1000),
      placeholder: limit(first.getAttribute("placeholder"), 1000),
      fieldName: limit(first.name, 500),
      htmlId: limit(group ? null : first.id, 500),
      inputType: limit(first.type, 100),
      autocomplete: limit(first.autocomplete, 255),
      controlType: type,
      required: elements.some((element) => element.required),
      multiple:
        type === "CHECKBOX_GROUP" || (type === "SELECT" && first.multiple),
      readOnly: false,
      disabled: false,
      min: limit(first.getAttribute("min"), 255),
      max: limit(first.getAttribute("max"), 255),
      step: limit(first.getAttribute("step"), 255),
      pattern: limit(first.getAttribute("pattern"), 5000),
      options,
      currentValues: values,
    };
  }
  function scan() {
    const all = Array.from(
      document.querySelectorAll("input, textarea, select"),
    );
    const processed = new Set(),
      fields = [];
    let skipped = 0;
    for (const element of all) {
      if (processed.has(element) || !usable(element)) continue;
      let elements = [element],
        type;
      if (element instanceof HTMLSelectElement) type = "SELECT";
      else if (element instanceof HTMLTextAreaElement) type = "TEXTAREA";
      else if (element.type === "radio" || element.type === "checkbox") {
        if (element.name)
          elements = all.filter(
            (other) =>
              other instanceof HTMLInputElement &&
              other.type === element.type &&
              other.name === element.name &&
              other.form === element.form,
          );
        type =
          element.type === "radio"
            ? "RADIO_GROUP"
            : elements.length > 1
              ? "CHECKBOX_GROUP"
              : "CHECKBOX";
      } else type = scalarTypes.get(element.type);
      elements.forEach((item) => processed.add(item));
      if (!type || fields.length >= 100 || elements.some(sensitive)) {
        skipped++;
        continue;
      }
      const observation = describe(elements, type, fields.length + 1);
      if (!observation) {
        skipped++;
        continue;
      }
      records.set(observation.clientFieldId, { elements, type, observation });
      fields.push(observation);
    }
    return { scanId, fields, skipped };
  }
  function emit(element) {
    element.dispatchEvent(new Event("input", { bubbles: true }));
    element.dispatchEvent(new Event("change", { bubbles: true }));
  }
  function setNative(element, property, value) {
    const prototype =
      element instanceof HTMLInputElement
        ? HTMLInputElement.prototype
        : element instanceof HTMLTextAreaElement
          ? HTMLTextAreaElement.prototype
          : HTMLSelectElement.prototype;
    Object.getOwnPropertyDescriptor(prototype, property).set.call(
      element,
      value,
    );
  }
  function applyOne(record, values) {
    const { elements, type, observation } = record,
      first = elements[0];
    // Revalidate the observed controls and values before applying a server response.
    if (
      !elements.every((element) => element.isConnected) ||
      !usable(first) ||
      !Array.isArray(values) ||
      !values.length ||
      !values.every((value) => typeof value === "string")
    )
      return false;
    if (
      JSON.stringify(describe(elements, type, 0)?.options) !==
      JSON.stringify(observation.options)
    )
      return false;
    const now = currentValues(elements, type);
    if (JSON.stringify(now) !== JSON.stringify(observation.currentValues))
      return false;
    if (JSON.stringify(now) === JSON.stringify(values)) return false;
    // Do not overwrite populated scalar or choice fields. A binary checkbox has an explicit false state.
    if (now.length && type !== "CHECKBOX") return false;
    if (type === "SELECT") {
      if (
        (!first.multiple && values.length !== 1) ||
        values.some(
          (value) =>
            !Array.from(first.options).some(
              (option) =>
                option.value === value &&
                !placeholder(option) &&
                !option.matches(":disabled"),
            ),
        )
      )
        return false;
      for (const option of first.options)
        option.selected = values.includes(option.value);
      emit(first);
    } else if (type === "RADIO_GROUP" || type === "CHECKBOX_GROUP") {
      if (
        (type === "RADIO_GROUP" && values.length !== 1) ||
        values.some(
          (value) =>
            elements.filter(
              (element) => usable(element) && element.value === value,
            ).length !== 1,
        )
      )
        return false;
      for (const element of elements.filter(usable)) {
        const checked = values.includes(element.value);
        if (element.checked !== checked) {
          setNative(element, "checked", checked);
          emit(element);
        }
      }
    } else if (type === "CHECKBOX") {
      if (
        values.length !== 1 ||
        !["true", "false"].includes(values[0]) ||
        (first.required && values[0] === "false")
      )
        return false;
      setNative(first, "checked", values[0] === "true");
      emit(first);
    } else {
      if (values.length !== 1) return false;
      setNative(first, "value", values[0]);
      if (first.value !== values[0] || !first.validity.valid) {
        setNative(first, "value", "");
        return false;
      }
      emit(first);
    }
    return true;
  }
  const result = scan();
  globalThis.autofillHarness = {
    result,
    apply(id, fields) {
      if (id !== scanId) return { applied: 0, skipped: fields.length };
      let applied = 0;
      for (const field of fields) {
        const record = records.get(field.clientFieldId);
        if (
          record &&
          ["MATCHED", "INFERRED"].includes(field.status) &&
          applyOne(record, field.responseValues)
        )
          applied++;
      }
      // A scan is single-use; scan again to resolve after any page changes.
      records.clear();
      return { applied, skipped: fields.length - applied };
    },
  };
})();
