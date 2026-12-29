import { useEffect } from 'react';

/**
 * Sets the document title and robots meta for the current page.
 * Private pages should pass { noindex: true } so they are not indexed.
 */
const usePageMeta = (title, description, { noindex = false } = {}) => {
  useEffect(() => {
    document.title = title;
    let robots = document.querySelector('meta[name="robots"]');
    if (!robots) {
      robots = document.createElement('meta');
      robots.setAttribute('name', 'robots');
      document.head.appendChild(robots);
    }
    robots.setAttribute('content', noindex ? 'noindex, nofollow' : 'index, follow');

    let descriptionMeta = document.querySelector('meta[name="description"]');
    if (description && descriptionMeta) {
      descriptionMeta.setAttribute('content', description);
    }
  }, [title, description, noindex]);
};

export default usePageMeta;
