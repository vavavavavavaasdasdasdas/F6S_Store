(() => {
    const triggerPrint = () => window.print();
    document.querySelectorAll('[data-print-invoice]').forEach((btn) => {
        btn.addEventListener('click', triggerPrint);
    });
    const params = new URLSearchParams(window.location.search);
    if (params.get('print') === 'true') {
        window.addEventListener('load', () => {
            setTimeout(() => window.print(), 250);
        });
    }
})();
