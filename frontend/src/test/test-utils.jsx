globalThis.IS_REACT_ACT_ENVIRONMENT = true;
import React, { act } from 'react';
import { createRoot } from 'react-dom/client';

let mountedRoots = [];

export function render(ui, options = {}) {
  cleanup();
  const { wrapper: Wrapper } = options;
  const container = document.createElement('div');
  document.body.appendChild(container);

  const root = createRoot(container);
  mountedRoots.push({ root, container });
  const element = Wrapper ? React.createElement(Wrapper, null, ui) : ui;

  act(() => {
    root.render(element);
  });

  return {
    container,
    unmount: () => {
      act(() => {
        root.unmount();
      });
      container.remove();
      mountedRoots = mountedRoots.filter((entry) => entry.container !== container);
    },
    rerender: (newUi) => {
      const newElement = Wrapper ? React.createElement(Wrapper, null, newUi) : newUi;
      act(() => {
        root.render(newElement);
      });
    }
  };
}

export function cleanup() {
  for (const { root, container } of mountedRoots) {
    try {
      act(() => {
        root.unmount();
      });
    } catch { /* ignore unmount during teardown */ }
    container.remove();
  }
  mountedRoots = [];
}

function matchText(node, textOrRegex) {
  if (!node) return false;
  const content = node.textContent || '';
  if (typeof textOrRegex === 'string') {
    return content.toLowerCase().includes(textOrRegex.toLowerCase());
  }
  return textOrRegex.test(content);
}

function queryElementsByRole(role) {
  const selectors = [`[role="${role}"]`];
  if (role === 'button') {
    selectors.push('button', 'input[type="button"]', 'input[type="submit"]', 'input[type="reset"]');
  } else if (role === 'link') {
    selectors.push('a[href]');
  } else if (role === 'textbox') {
    selectors.push('input:not([type="checkbox"]):not([type="radio"]):not([type="submit"]):not([type="button"])', 'textarea');
  } else if (role === 'img') {
    selectors.push('img');
  } else if (role === 'heading') {
    selectors.push('h1', 'h2', 'h3', 'h4', 'h5', 'h6');
  } else {
    selectors.push(role);
  }
  const seen = new Set();
  const results = [];
  for (const el of document.querySelectorAll(selectors.join(', '))) {
    if (!seen.has(el)) {
      seen.add(el);
      results.push(el);
    }
  }
  return results;
}

function getAccessibleName(el) {
  const ariaLabel = el.getAttribute('aria-label');
  if (ariaLabel) return ariaLabel;
  const labelledBy = el.getAttribute('aria-labelledby');
  if (labelledBy) {
    const labelText = labelledBy
      .split(/\s+/)
      .map((id) => document.getElementById(id)?.textContent || '')
      .join(' ')
      .trim();
    if (labelText) return labelText;
  }
  const text = (el.textContent || '').trim();
  if (text) return text;
  const title = el.getAttribute('title');
  if (title) return title;
  const alt = el.getAttribute('alt');
  if (alt) return alt;
  if (el.tagName === 'INPUT' && (el.type === 'button' || el.type === 'submit' || el.type === 'reset')) {
    return el.value || '';
  }
  return '';
}

function matchesName(el, expected) {
  const name = getAccessibleName(el);
  if (expected instanceof RegExp) return expected.test(name);
  return name.toLowerCase().includes(String(expected).toLowerCase());
}

export const screen = {
  getByText: (textOrRegex) => {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT);
    let node;
    let candidates = [];
    while ((node = walker.nextNode())) {
      if (matchText(node, textOrRegex)) {
        candidates.push(node);
      }
    }
    // Return innermost candidate
    for (let i = candidates.length - 1; i >= 0; i--) {
      const cand = candidates[i];
      const hasMatchingChild = Array.from(cand.children).some(child => matchText(child, textOrRegex));
      if (!hasMatchingChild) {
        return cand;
      }
    }
    if (candidates.length > 0) return candidates[candidates.length - 1];
    throw new Error(`Unable to find element with text: ${textOrRegex}`);
  },
  getAllByText: (textOrRegex) => {
    const walker = document.createTreeWalker(document.body, NodeFilter.SHOW_ELEMENT);
    let node;
    let candidates = [];
    while ((node = walker.nextNode())) {
      if (matchText(node, textOrRegex)) {
        candidates.push(node);
      }
    }
    const innermost = candidates.filter(cand =>
      !Array.from(cand.children).some(child => matchText(child, textOrRegex))
    );
    if (innermost.length > 0) return innermost;
    if (candidates.length > 0) return candidates;
    throw new Error(`Unable to find elements with text: ${textOrRegex}`);
  },
  queryAllByText: (textOrRegex) => {
    try {
      return screen.getAllByText(textOrRegex);
    } catch {
      return [];
    }
  },
  findByText: async (textOrRegex, options = {}) => {
    return waitFor(() => screen.getByText(textOrRegex), options);
  },
  queryByText: (textOrRegex) => {
    try {
      return screen.getByText(textOrRegex);
    } catch {
      return null;
    }
  },
  getAllByRole: (role, options = {}) => {
    const elements = queryElementsByRole(role);
    const filtered = options.name !== undefined
      ? elements.filter((el) => matchesName(el, options.name))
      : elements;
    if (filtered.length > 0) return filtered;
    throw new Error(`Unable to find element with role: ${role}`);
  },
  getByRole: (role, options = {}) => {
    return screen.getAllByRole(role, options)[0];
  },
  queryByRole: (role, options = {}) => {
    try {
      return screen.getByRole(role, options);
    } catch {
      return null;
    }
  },
  getByTestId: (testId) => {
    const el = document.querySelector(`[data-testid="${testId}"]`);
    if (el) return el;
    throw new Error(`Unable to find element with data-testid: ${testId}`);
  },
  queryByTestId: (testId) => document.querySelector(`[data-testid="${testId}"]`),
  getAllByTestId: (testId) => {
    const els = Array.from(document.querySelectorAll(`[data-testid="${testId}"]`));
    if (els.length > 0) return els;
    throw new Error(`Unable to find elements with data-testid: ${testId}`);
  },
  getByTitle: (titleOrRegex) => {
    const els = Array.from(document.querySelectorAll('[title]'));
    const match = els.find((el) => {
      const title = el.getAttribute('title') || '';
      return titleOrRegex instanceof RegExp ? titleOrRegex.test(title) : title.includes(titleOrRegex);
    });
    if (match) return match;
    throw new Error(`Unable to find element with title: ${titleOrRegex}`);
  },
  queryByTitle: (titleOrRegex) => {
    try {
      return screen.getByTitle(titleOrRegex);
    } catch {
      return null;
    }
  },
  getByPlaceholderText: (textOrRegex) => {
    const inputs = Array.from(document.querySelectorAll('input, textarea'));
    const match = inputs.find(el => {
      const placeholder = el.getAttribute('placeholder') || '';
      return textOrRegex instanceof RegExp ? textOrRegex.test(placeholder) : placeholder.includes(textOrRegex);
    });
    if (match) return match;
    throw new Error(`Unable to find element with placeholder: ${textOrRegex}`);
  },
  queryByPlaceholderText: (textOrRegex) => {
    try {
      return screen.getByPlaceholderText(textOrRegex);
    } catch {
      return null;
    }
  },
  getByLabelText: (textOrRegex) => {
    const labels = Array.from(document.querySelectorAll('label'));
    const label = labels.find(l => {
      const text = l.textContent || '';
      return textOrRegex instanceof RegExp ? textOrRegex.test(text) : text.includes(textOrRegex);
    });
    if (label) {
      if (label.htmlFor) {
        const input = document.getElementById(label.htmlFor);
        if (input) return input;
      }
      const nested = label.querySelector('input, select, textarea');
      if (nested) return nested;
    }
    throw new Error(`Unable to find element with label: ${textOrRegex}`);
  }
};

export async function waitFor(callback, options = {}) {
  const { timeout = 2000, interval = 20 } = options;
  const start = Date.now();
  let lastErr;
  while (Date.now() - start < timeout) {
    try {
      return await callback();
    } catch (err) {
      lastErr = err;
      await new Promise(r => setTimeout(r, interval));
    }
  }
  throw lastErr;
}

export function fireEvent(element, event) {
  let result = false;
  act(() => {
    result = element.dispatchEvent(event);
  });
  return result;
}

fireEvent.click = (element) => {
    act(() => {
      if (element.tagName === 'LABEL') {
        const input = element.querySelector('input') || (element.htmlFor ? document.getElementById(element.htmlFor) : null);
        if (input && typeof input.click === 'function') {
          input.click();
        }
      }
      if (typeof element.click === 'function') {
        element.click();
      } else {
        element.dispatchEvent(new MouseEvent('click', { bubbles: true, cancelable: true }));
      }
      if (element.tagName === 'LABEL') {
        const input = element.querySelector('input') || (element.htmlFor ? document.getElementById(element.htmlFor) : null);
        if (input) {
          if (input.type === 'radio' || input.type === 'checkbox') {
            input.checked = true;
          }
          input.dispatchEvent(new Event('change', { bubbles: true, cancelable: true }));
        }
      }

      // In JSDOM, clicking a submit button does not automatically dispatch submit on the parent form
      if ((element.tagName === 'BUTTON' && (!element.type || element.type === 'submit')) ||
          (element.tagName === 'INPUT' && element.type === 'submit')) {
        const form = element.form || element.closest('form');
        if (form && !element.disabled) {
          let submitted = false;
          const onFormSubmit = () => { submitted = true; };
          form.addEventListener('submit', onFormSubmit, { once: true });
          if (typeof form.requestSubmit === 'function') {
            try {
              form.requestSubmit(element);
            } catch {
              form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
            }
          }
          if (!submitted) {
            form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
          }
          form.removeEventListener('submit', onFormSubmit);
        }
      }
    });
  };

fireEvent.change = (element, eventInit = {}) => {
    act(() => {
      const val = eventInit.target && 'value' in eventInit.target
        ? eventInit.target.value
        : element.value;

      if (eventInit.target) {
        for (const [key, propVal] of Object.entries(eventInit.target)) {
          if (key !== 'value') {
            try { element[key] = propVal; } catch {}
          }
        }
      }

      element.value = val;

      const prototype = Object.getPrototypeOf(element);
      const descriptor = Object.getOwnPropertyDescriptor(prototype, 'value')
        || Object.getOwnPropertyDescriptor(HTMLInputElement.prototype, 'value')
        || Object.getOwnPropertyDescriptor(HTMLTextAreaElement.prototype, 'value')
        || Object.getOwnPropertyDescriptor(HTMLSelectElement.prototype, 'value');
      if (descriptor && descriptor.set) {
        try { descriptor.set.call(element, val); } catch {}
      }

      if (element._valueTracker) {
        element._valueTracker.setValue(String(val) + '__prev__');
      }

      element.dispatchEvent(new Event('input', { bubbles: true, cancelable: true }));
      element.dispatchEvent(new Event('change', { bubbles: true, cancelable: true }));
    });
  };

fireEvent.submit = (element) => {
    act(() => {
      const form = element.tagName === 'FORM' ? element : (element.form || element.closest('form'));
      if (form) {
        let submitted = false;
        const onFormSubmit = () => { submitted = true; };
        form.addEventListener('submit', onFormSubmit, { once: true });
        if (typeof form.requestSubmit === 'function') {
          try {
            form.requestSubmit();
          } catch {
            form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
          }
        }
        if (!submitted) {
          form.dispatchEvent(new Event('submit', { bubbles: true, cancelable: true }));
        }
        form.removeEventListener('submit', onFormSubmit);
      }
    });
  };

export { act };
